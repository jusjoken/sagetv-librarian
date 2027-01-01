package librarian;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Queue of recordings to relocate, persisted in librarian/queue as "mediaFileId:dueMillis;...". */
final class Engine {
  private static final String QUEUE = "queue";

  private final Config config;
  private final Planner planner;
  private final Notifier notifier;
  private final Map<Integer, Long> queue = new LinkedHashMap<>();
  private ScheduledExecutorService executor;

  Engine(Config config) {
    this.config = config;
    this.planner = new Planner(config);
    this.notifier = new Notifier(config);
  }

  synchronized void start() {
    executor = Executors.newSingleThreadScheduledExecutor(r -> {
      Thread t = new Thread(r, "Librarian");
      t.setDaemon(true);
      return t;
    });
    load();
    long earliest = System.currentTimeMillis() + STARTUP_GRACE_MILLIS;
    for (Map.Entry<Integer, Long> e : queue.entrySet()) schedule(e.getKey(), Math.max(e.getValue(), earliest));
    if (!queue.isEmpty()) Log.info("resumed " + queue.size() + " queued recording(s)");
    if (config.sweepOnStart()) executor.schedule(this::sweep, 2, TimeUnit.MINUTES);
  }

  synchronized void stop() {
    if (executor != null) executor.shutdownNow();
    executor = null;
  }

  /** Grace period for partial recordings, which only ever signal RecordingStopped. */
  static final long PARTIAL_GRACE_MILLIS = 60000L;
  /** Minimum wait after RecordingCompleted so other plugins' handlers (comskip queues) have run. */
  static final long COMPLETE_GRACE_MILLIS = 30000L;
  /** Wait between checks while another tool still works on the recording. */
  static final long POSTPONE_MILLIS = 60000L;
  /** Extra wait at startup so SageTV's own startup verification finishes first. */
  static final long STARTUP_GRACE_MILLIS = 90000L;

  /**
   * Called for RecordingCompleted / RecordingStopped. SageTV posts RecordingStopped first, before
   * it embeds metadata into the file, and RecordingCompleted afterwards for complete recordings.
   * Complete recordings are therefore taken from RecordingCompleted only; RecordingStopped is used
   * for partial recordings, with a grace period so the core has finished with the file.
   */
  synchronized void enqueue(sage.MediaFile mf, String event) {
    if (mf == null) return;
    boolean complete = Sage.bool("IsCompleteRecording", mf);
    if ("RecordingStopped".equals(event) && complete) return;
    int id = Sage.integer("GetMediaFileID", mf);
    if (queue.containsKey(id)) return;
    long delay = Math.max(config.delayMinutes() * 60000L, complete ? COMPLETE_GRACE_MILLIS : PARTIAL_GRACE_MILLIS);
    long due = System.currentTimeMillis() + delay;
    queue.put(id, due);
    save();
    Log.info("queued " + describe(mf) + " (" + event + (complete ? "" : ", partial") + ", due in " + (delay / 1000) + " s)");
    schedule(id, due);
  }

  /**
   * SageTV removed a media file (keep-at-most, disk space, user delete, lost file). If it lived in
   * one of our library folders, tell Emby/Plex so the stale entry disappears.
   */
  void removed(sage.MediaFile mf) {
    File[] files;
    try {
      files = mf.getFiles();
    } catch (RuntimeException e) {
      return;
    }
    if (files == null || files.length == 0 || executor == null) return;
    final File first = files[0];
    boolean ours = false;
    for (String root : new String[] { config.tvRoot(), config.movieRoot() }) {
      if (!root.isEmpty() && PathMap.isSameOrUnder(first, new File(root))) ours = true;
    }
    synchronized (this) {
      dequeue(Sage.integer("GetMediaFileID", mf));
    }
    if (!ours) return;
    Log.info("SageTV removed relocated recording " + first + "; notifying Emby/Plex");
    executor.schedule(() -> {
      for (File f : files) {
        for (File[] pair : Mover.sidecars(f, f)) Mover.removeQuietly(pair[0]);
      }
      notifier.filesRemoved(files);
    }, 5, TimeUnit.SECONDS);
  }

  /** Queues every completed recording in a recording directory that the rules would relocate. */
  synchronized void sweep() {
    if (executor == null) return;
    int added = 0;
    try {
      Object files = Sage.call("GetMediaFiles", "T");
      if (files instanceof Object[]) {
        for (Object o : (Object[]) files) {
          if (!(o instanceof sage.MediaFile)) continue;
          sage.MediaFile mf = (sage.MediaFile) o;
          int id = Sage.integer("GetMediaFileID", mf);
          if (queue.containsKey(id)) continue;
          try {
            planner.plan(mf);
          } catch (Skip s) {
            continue;
          } catch (RuntimeException e) {
            continue;
          }
          queue.put(id, System.currentTimeMillis());
          schedule(id, System.currentTimeMillis());
          added++;
        }
      }
      save();
    } catch (RuntimeException e) {
      Log.error("sweep failed", e);
    }
    Log.info("sweep queued " + added + " recording(s)");
    status(new java.text.SimpleDateFormat("HH:mm").format(new java.util.Date()) + " scan queued " + added + " recording(s)");
  }

  private void schedule(int id, long due) {
    if (executor == null) return;
    long delay = Math.max(0, due - System.currentTimeMillis());
    executor.schedule(() -> process(id), delay, TimeUnit.MILLISECONDS);
  }

  private void process(int id) {
    if (!config.enabled()) {
      Log.info("disabled; leaving media file " + id + " in the queue");
      return;
    }
    Object o = Sage.call("GetMediaFileForID", id);
    if (!(o instanceof sage.MediaFile)) {
      Log.info("media file " + id + " no longer exists; dropping from queue");
      dequeue(id);
      return;
    }
    sage.MediaFile mf = (sage.MediaFile) o;
    try {
      File[] files = mf.getFiles();
      String wait = files == null ? null : Coexistence.waitReason(mf, files, config.settleSeconds() * 1000L);
      if (wait != null) {
        Log.info("postponing " + describe(mf) + ": " + wait);
        synchronized (this) {
          long due = System.currentTimeMillis() + POSTPONE_MILLIS;
          queue.put(id, due);
          save();
          schedule(id, due);
        }
        return;
      }
      Plan plan = planner.plan(mf);
      if (config.dryRun()) {
        Log.info("DRY RUN would relocate " + plan);
        status("dry run:", plan.destination());
        dequeue(id);
        return;
      }
      relocate(mf, plan);
      dequeue(id);
    } catch (Skip s) {
      Log.info("skipping " + describe(mf) + ": " + s.getMessage());
      dequeue(id);
    } catch (RuntimeException e) {
      Log.error("failed processing " + describe(mf) + "; will retry in 30 min", e);
      status("FAILED (see log)", mf.getFiles() != null && mf.getFiles().length > 0 ? mf.getFiles()[0] : new File("?"));
      synchronized (this) {
        long due = System.currentTimeMillis() + 30 * 60000L;
        queue.put(id, due);
        save();
        schedule(id, due);
      }
    }
  }

  private void relocate(sage.MediaFile mf, Plan plan) {
    Log.info("relocating " + plan);
    File root = new File(plan.kind == Plan.Kind.MOVIE ? config.movieRoot() : config.tvRoot());
    List<Mover.Method> how = new ArrayList<>();
    for (int i = 0; i < plan.sources.length; i++) {
      try {
        how.add(Mover.place(plan.sources[i], plan.destinations[i]));
      } catch (java.io.IOException e) {
        for (int j = 0; j < i; j++) Mover.removeQuietly(plan.destinations[j]);
        Mover.pruneEmptyDirs(plan.destinations[0], root);
        throw new RuntimeException("could not place file at " + plan.destinations[i] + ": " + e.getMessage(), e);
      }
    }
    if (!Relinker.relink(mf, plan.destinations)) {
      for (File d : plan.destinations) Mover.removeQuietly(d);
      Mover.pruneEmptyDirs(plan.destinations[0], root);
      throw new RuntimeException("SageTV refused to relink the recording (see FAILED in MediaFile.setFiles above)");
    }
    int sidecars = 0;
    for (int i = 0; i < plan.sources.length; i++) {
      File leftover = new File(plan.sources[i].getPath() + ".delete");
      if (leftover.exists()) Mover.removeQuietly(leftover);
      for (File[] pair : Mover.sidecars(plan.sources[i], plan.destinations[i])) {
        if (Mover.moveSidecar(pair[0], pair[1])) sidecars++;
      }
    }
    if (plan.archive) {
      Sage.call("MoveFileToLibrary", mf);
    }
    if (config.writeNfo()) {
      try {
        Nfo.write(plan.destinations, planner.info(mf, plan));
      } catch (RuntimeException e) {
        Log.error("NFO metadata lookup failed", e);
      }
    }
    Log.info("relocated via " + how + (sidecars > 0 ? " with " + sidecars + " sidecar(s)" : "") + ": " + plan.destination()
        + (plan.multiSegment() ? " (+" + (plan.sources.length - 1) + " part(s))" : ""));
    status("relocated", plan.destination());
    for (File d : plan.destinations) notifier.fileAdded(d);
  }

  private synchronized void dequeue(int id) {
    if (queue.remove(id) != null) save();
  }

  private void load() {
    queue.clear();
    for (String entry : config.get(QUEUE, "").split(";")) {
      int colon = entry.indexOf(':');
      if (colon <= 0) continue;
      try {
        queue.put(Integer.parseInt(entry.substring(0, colon)), Long.parseLong(entry.substring(colon + 1)));
      } catch (NumberFormatException ignored) {
        // skip malformed entry
      }
    }
  }

  private void save() {
    StringBuilder sb = new StringBuilder();
    for (Map.Entry<Integer, Long> e : queue.entrySet()) {
      if (sb.length() > 0) sb.append(';');
      sb.append(e.getKey()).append(':').append(e.getValue());
    }
    config.put(QUEUE, sb.toString());
  }

  private void status(String s) {
    config.put(Config.STATUS, s);
  }

  /** Short status for the settings screen: "HH:mm verb filename". */
  private void status(String verb, File f) {
    String name = f.getName();
    if (name.length() > 48) name = name.substring(0, 45) + "...";
    config.put(Config.STATUS, new java.text.SimpleDateFormat("HH:mm").format(new java.util.Date()) + " " + verb + " " + name);
  }

  static String describe(sage.MediaFile mf) {
    try {
      File[] files = mf.getFiles();
      return Sage.string("GetMediaTitle", mf) + " [" + (files != null && files.length > 0 ? files[0] : "?") + "]";
    } catch (RuntimeException e) {
      return String.valueOf(mf);
    }
  }

  List<String> validateConfig() {
    List<File> dirs = new ArrayList<>();
    Object vd = Sage.call("GetVideoDirectories");
    if (vd instanceof File[]) for (File f : (File[]) vd) dirs.add(f);
    return config.validate(dirs.toArray(new File[0]));
  }
}
