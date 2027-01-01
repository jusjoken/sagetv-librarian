package librarian;

import java.util.ArrayList;
import java.util.List;

/** Plugin settings, persisted in Sage.properties under librarian/. */
final class Config {
  static final String PREFIX = "librarian/";

  static final String ENABLED = "enabled";
  static final String DRY_RUN = "dry_run";
  static final String TV_ROOT = "tv_root";
  static final String MOVIE_ROOT = "movie_root";
  static final String HANDLE_FAVORITES = "handle_favorites";
  static final String HANDLE_MANUAL = "handle_manual";
  static final String HANDLE_OTHER = "handle_other";
  static final String ARCHIVE_TV = "archive_tv";
  static final String ARCHIVE_MOVIES = "archive_movies";
  static final String DELAY_MINUTES = "delay_minutes";
  static final String MULTI_SEGMENT = "multi_segment";
  static final String SETTLE_SECONDS = "sidecar_settle_seconds";
  static final String MULTI_SKIP = "skip";
  static final String MULTI_PARTS = "parts";
  static final String SWEEP_ON_START = "sweep_on_start";
  static final String WRITE_NFO = "write_nfo";
  static final String EMBY_URL = "emby_url";
  static final String EMBY_API_KEY = "emby_api_key";
  static final String EMBY_PATH_MAP = "emby_path_map";
  static final String PLEX_URL = "plex_url";
  static final String PLEX_TOKEN = "plex_token";
  static final String PLEX_PATH_MAP = "plex_path_map";
  static final String PROCESS_NOW = "process_now";
  /** Convenience mirror of SageTV's core option (not a Librarian property): how recordings *found* by an import scan are classified. */
  static final String FOUND_RECORDINGS = "found_recordings";
  static final String CORE_FOUND_RECORDINGS = "enable_converting_imported_videos_to_tv_recordings";
  static final String FOUND_AS_RECORDINGS = "recordings", FOUND_AS_VIDEOS = "imported videos";
  static final String STATUS = "status";

  static final String[] SETTINGS = {
    ENABLED, DRY_RUN, TV_ROOT, MOVIE_ROOT, HANDLE_FAVORITES, HANDLE_MANUAL, HANDLE_OTHER,
    ARCHIVE_TV, ARCHIVE_MOVIES, DELAY_MINUTES, SETTLE_SECONDS, MULTI_SEGMENT, WRITE_NFO, SWEEP_ON_START, FOUND_RECORDINGS,
    EMBY_URL, EMBY_API_KEY, EMBY_PATH_MAP, PLEX_URL, PLEX_TOKEN, PLEX_PATH_MAP,
    PROCESS_NOW, STATUS
  };

  String get(String key, String def) {
    return sage.Sage.get(PREFIX + key, def);
  }

  boolean getBoolean(String key, boolean def) {
    return sage.Sage.getBoolean(PREFIX + key, def);
  }

  int getInt(String key, int def) {
    return sage.Sage.getInt(PREFIX + key, def);
  }

  void put(String key, String value) {
    sage.Sage.put(PREFIX + key, value == null ? "" : value);
  }

  void remove(String key) {
    sage.Sage.remove(PREFIX + key);
  }

  boolean enabled() { return getBoolean(ENABLED, true); }
  boolean dryRun() { return getBoolean(DRY_RUN, true); }
  String tvRoot() { return get(TV_ROOT, "").trim(); }
  String movieRoot() { return get(MOVIE_ROOT, "").trim(); }
  boolean handleFavorites() { return getBoolean(HANDLE_FAVORITES, true); }
  boolean handleManual() { return getBoolean(HANDLE_MANUAL, false); }
  boolean handleOther() { return getBoolean(HANDLE_OTHER, false); }
  boolean archiveTv() { return getBoolean(ARCHIVE_TV, false); }
  boolean archiveMovies() { return getBoolean(ARCHIVE_MOVIES, false); }
  int delayMinutes() { return Math.max(0, getInt(DELAY_MINUTES, 0)); }
  int settleSeconds() { return Math.max(0, getInt(SETTLE_SECONDS, 120)); }
  /** Reads/writes the core property directly; true = recordings (SageTV default). */
  static String foundRecordings() {
    return sage.Sage.getBoolean(CORE_FOUND_RECORDINGS, true) ? FOUND_AS_RECORDINGS : FOUND_AS_VIDEOS;
  }

  static void setFoundRecordings(String choice) {
    sage.Sage.putBoolean(CORE_FOUND_RECORDINGS, !FOUND_AS_VIDEOS.equals(choice));
  }

  String multiSegment() { return MULTI_SKIP.equals(get(MULTI_SEGMENT, MULTI_PARTS)) ? MULTI_SKIP : MULTI_PARTS; }
  boolean writeNfo() { return getBoolean(WRITE_NFO, false); }
  boolean sweepOnStart() { return getBoolean(SWEEP_ON_START, false); }
  String embyUrl() { return get(EMBY_URL, "").trim(); }
  String embyApiKey() { return get(EMBY_API_KEY, "").trim(); }
  String plexUrl() { return get(PLEX_URL, "").trim(); }
  String plexToken() { return get(PLEX_TOKEN, "").trim(); }
  PathMap embyPathMap() { return PathMap.parse(get(EMBY_PATH_MAP, "")); }
  PathMap plexPathMap() { return PathMap.parse(get(PLEX_PATH_MAP, "")); }

  static int type(String key) {
    switch (key) {
      case ENABLED: case DRY_RUN: case HANDLE_FAVORITES: case HANDLE_MANUAL: case HANDLE_OTHER:
      case ARCHIVE_TV: case ARCHIVE_MOVIES: case SWEEP_ON_START: case WRITE_NFO:
        return sage.SageTVPlugin.CONFIG_BOOL;
      case DELAY_MINUTES: case SETTLE_SECONDS:
        return sage.SageTVPlugin.CONFIG_INTEGER;
      case MULTI_SEGMENT: case FOUND_RECORDINGS:
        return sage.SageTVPlugin.CONFIG_CHOICE;
      case TV_ROOT: case MOVIE_ROOT:
        return sage.SageTVPlugin.CONFIG_DIRECTORY;
      case EMBY_API_KEY: case PLEX_TOKEN:
        return sage.SageTVPlugin.CONFIG_PASSWORD;
      case PROCESS_NOW:
        return sage.SageTVPlugin.CONFIG_BUTTON;
      default:
        return sage.SageTVPlugin.CONFIG_TEXT;
    }
  }

  /** The STV shows about three lines of help; keep every string within this budget. */
  static final int MAX_HELP_LENGTH = 120;

  static String label(String key) {
    switch (key) {
      case ENABLED: return "Enabled";
      case DRY_RUN: return "Dry run (log only)";
      case TV_ROOT: return "TV library folder";
      case MOVIE_ROOT: return "Movie library folder";
      case HANDLE_FAVORITES: return "Relocate favorite recordings";
      case HANDLE_MANUAL: return "Relocate manual recordings";
      case HANDLE_OTHER: return "Relocate other recordings";
      case ARCHIVE_TV: return "Archive relocated episodes";
      case ARCHIVE_MOVIES: return "Archive relocated movies";
      case DELAY_MINUTES: return "Delay before relocating (minutes)";
      case SETTLE_SECONDS: return "Wait while sidecars change (seconds)";
      case MULTI_SEGMENT: return "Split recordings (several files)";
      case FOUND_RECORDINGS: return "SageTV: found recordings count as";
      case WRITE_NFO: return "Write .nfo metadata files";
      case SWEEP_ON_START: return "Scan recording folders at startup";
      case EMBY_URL: return "Emby server URL";
      case EMBY_API_KEY: return "Emby API key";
      case EMBY_PATH_MAP: return "Emby path mapping";
      case PLEX_URL: return "Plex server URL";
      case PLEX_TOKEN: return "Plex token";
      case PLEX_PATH_MAP: return "Plex path mapping";
      case PROCESS_NOW: return "Process now";
      case STATUS: return "Last activity";
      default: return key;
    }
  }

  static String help(String key) {
    switch (key) {
      case ENABLED: return "Turn Librarian on or off. Queued recordings wait while it is off.";
      case DRY_RUN: return "Only log what would be moved. Turn off once folders and mappings are right.";
      case TV_ROOT: return "Emby/Plex TV folder as SageTV sees it. Must not be a recording directory.";
      case MOVIE_ROOT: return "Emby/Plex movie folder as SageTV sees it. Must not be a recording directory.";
      case HANDLE_FAVORITES: return "Move completed favorite recordings into the TV or movie folder.";
      case HANDLE_MANUAL: return "Also move manual and timed recordings.";
      case HANDLE_OTHER: return "Also move intelligent recordings and live TV. Usually off.";
      case ARCHIVE_TV: return "Archived recordings are never auto-deleted and ignore keep-at-most.";
      case ARCHIVE_MOVIES: return "Archived recordings are never auto-deleted and ignore keep-at-most.";
      case DELAY_MINUTES: return "Wait after a recording completes, e.g. for comskip. 0 = right away.";
      case SETTLE_SECONDS: return "Postpone while comskip/other tools are still writing .edl/.log/.txt files. 0 = off.";
      case MULTI_SEGMENT: return "parts: move as '- pt1', '- pt2' (Plex stacks them, Emby shows part 1). skip: leave in place.";
      case FOUND_RECORDINGS: return "Core SageTV option (Video Library setup). Import-scan finds only; files Librarian moves stay recordings.";
      case WRITE_NFO: return "Write Kodi-style .nfo (title, plot, aired, S/E, genres, cast) from the guide. Needs the NFO reader/agent in Emby/Plex.";
      case SWEEP_ON_START: return "When SageTV starts, queue matching recordings still in the recording folders.";
      case EMBY_URL: return "e.g. http://emby:8096. Empty = no Emby notifications.";
      case EMBY_API_KEY: return "Emby > Settings > Advanced > API Keys.";
      case EMBY_PATH_MAP: return "SageTV folder=Emby folder, pairs separated by ';'. Empty if both see the same paths.";
      case PLEX_URL: return "e.g. http://plex:32400. Empty = no Plex notifications.";
      case PLEX_TOKEN: return "The Plex server's X-Plex-Token.";
      case PLEX_PATH_MAP: return "SageTV folder=Plex folder, pairs separated by ';'. Empty if both see the same paths.";
      case PROCESS_NOW: return "Queue every matching completed recording now. Honours dry run.";
      case STATUS: return "Details are in sagetv_0.txt, lines tagged [Librarian].";
      default: return "";
    }
  }

  /** Checks for configuration mistakes that could damage a library; returns problems (empty if OK). */
  List<String> validate(java.io.File[] recordingDirs) {
    List<String> problems = new ArrayList<>();
    for (String root : new String[] { tvRoot(), movieRoot() }) {
      if (root.isEmpty()) continue;
      java.io.File dir = new java.io.File(root);
      if (!dir.isDirectory()) {
        problems.add("Library folder does not exist: " + root);
        continue;
      }
      for (java.io.File rec : recordingDirs) {
        if (PathMap.isSameOrUnder(dir, rec)) {
          problems.add("Library folder " + root + " is inside recording directory " + rec + "; relocated files would stay subject to disk-space deletion");
        }
      }
    }
    if (tvRoot().isEmpty() && movieRoot().isEmpty()) problems.add("No TV or movie library folder configured");
    return problems;
  }
}
