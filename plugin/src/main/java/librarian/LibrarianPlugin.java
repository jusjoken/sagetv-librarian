package librarian;

import java.util.List;
import java.util.Map;

/** SageTV plugin entry point (id "librarian"). */
public final class LibrarianPlugin implements sage.SageTVPlugin {
  private static final String[] EVENTS = { "RecordingCompleted", "RecordingStopped", "MediaFileRemoved" };

  private final sage.SageTVPluginRegistry registry;
  private final Config config = new Config();
  private Engine engine;

  public LibrarianPlugin(sage.SageTVPluginRegistry registry) {
    this.registry = registry;
  }

  @Override
  public void start() {
    Log.info("starting " + getClass().getPackage().getImplementationVersion());
    engine = new Engine(config);
    List<String> problems = engine.validateConfig();
    for (String p : problems) Log.warn("configuration: " + p);
    if (!Relinker.available()) Log.warn("running without videoDirectory correction");
    for (String e : EVENTS) registry.eventSubscribe(this, e);
    engine.start();
    Log.info("started; dry run=" + config.dryRun() + ", TV root=" + config.tvRoot() + ", movie root=" + config.movieRoot());
  }

  @Override
  public void stop() {
    for (String e : EVENTS) registry.eventUnsubscribe(this, e);
    if (engine != null) engine.stop();
    engine = null;
    Log.info("stopped");
  }

  @Override
  public void destroy() {
  }

  @Override
  public void sageEvent(String eventName, @SuppressWarnings("rawtypes") Map eventVars) {
    if (engine == null || !config.enabled()) return;
    Object mf = eventVars == null ? null : eventVars.get("MediaFile");
    if (!(mf instanceof sage.MediaFile)) return;
    if ("MediaFileRemoved".equals(eventName)) engine.removed((sage.MediaFile) mf);
    else engine.enqueue((sage.MediaFile) mf, eventName);
  }

  @Override
  public String[] getConfigSettings() {
    return Config.SETTINGS.clone();
  }

  @Override
  public String getConfigValue(String setting) {
    switch (setting) {
      case Config.PROCESS_NOW: return "Run";
      case Config.STATUS: return config.get(Config.STATUS, "nothing yet");
      case Config.ENABLED: return String.valueOf(config.enabled());
      case Config.DRY_RUN: return String.valueOf(config.dryRun());
      case Config.HANDLE_FAVORITES: return String.valueOf(config.handleFavorites());
      case Config.HANDLE_MANUAL: return String.valueOf(config.handleManual());
      case Config.HANDLE_OTHER: return String.valueOf(config.handleOther());
      case Config.ARCHIVE_TV: return String.valueOf(config.archiveTv());
      case Config.ARCHIVE_MOVIES: return String.valueOf(config.archiveMovies());
      case Config.SWEEP_ON_START: return String.valueOf(config.sweepOnStart());
      case Config.WRITE_NFO: return String.valueOf(config.writeNfo());
      case Config.DELAY_MINUTES: return String.valueOf(config.delayMinutes());
      case Config.MULTI_SEGMENT: return config.multiSegment();
      case Config.FOUND_RECORDINGS: return Config.foundRecordings();
      default: return config.get(setting, "");
    }
  }

  @Override
  public String[] getConfigValues(String setting) {
    return new String[] { getConfigValue(setting) };
  }

  @Override
  public int getConfigType(String setting) {
    return Config.type(setting);
  }

  @Override
  public void setConfigValue(String setting, String value) {
    if (Config.PROCESS_NOW.equals(setting)) {
      if (engine != null) new Thread(engine::sweep, "Librarian-sweep").start();
      return;
    }
    if (Config.STATUS.equals(setting)) return;
    if (Config.FOUND_RECORDINGS.equals(setting)) {
      Config.setFoundRecordings(value);
      Log.info("SageTV option '" + Config.CORE_FOUND_RECORDINGS + "' set to " + sage.Sage.getBoolean(Config.CORE_FOUND_RECORDINGS, true));
      return;
    }
    config.put(setting, value);
    if (engine != null && (Config.TV_ROOT.equals(setting) || Config.MOVIE_ROOT.equals(setting))) {
      for (String p : engine.validateConfig()) Log.warn("configuration: " + p);
    }
  }

  @Override
  public void setConfigValues(String setting, String[] values) {
    if (values != null && values.length > 0) setConfigValue(setting, values[0]);
  }

  @Override
  public String[] getConfigOptions(String setting) {
    if (Config.MULTI_SEGMENT.equals(setting)) return new String[] { Config.MULTI_PARTS, Config.MULTI_SKIP };
    if (Config.FOUND_RECORDINGS.equals(setting)) return new String[] { Config.FOUND_AS_RECORDINGS, Config.FOUND_AS_VIDEOS };
    return null;
  }

  @Override
  public String getConfigHelpText(String setting) {
    return Config.help(setting);
  }

  @Override
  public String getConfigLabel(String setting) {
    return Config.label(setting);
  }

  @Override
  public void resetConfig() {
    for (String s : Config.SETTINGS) {
      // FOUND_RECORDINGS mirrors a core SageTV option; a plugin reset must not change it.
      if (!Config.STATUS.equals(s) && !Config.PROCESS_NOW.equals(s) && !Config.FOUND_RECORDINGS.equals(s)) config.remove(s);
    }
  }
}
