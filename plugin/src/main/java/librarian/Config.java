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
  static final String MULTI_SKIP = "skip";
  static final String MULTI_PARTS = "parts";
  static final String SWEEP_ON_START = "sweep_on_start";
  static final String EMBY_URL = "emby_url";
  static final String EMBY_API_KEY = "emby_api_key";
  static final String EMBY_PATH_MAP = "emby_path_map";
  static final String PLEX_URL = "plex_url";
  static final String PLEX_TOKEN = "plex_token";
  static final String PLEX_PATH_MAP = "plex_path_map";
  static final String PROCESS_NOW = "process_now";
  static final String STATUS = "status";

  static final String[] SETTINGS = {
    ENABLED, DRY_RUN, TV_ROOT, MOVIE_ROOT, HANDLE_FAVORITES, HANDLE_MANUAL, HANDLE_OTHER,
    ARCHIVE_TV, ARCHIVE_MOVIES, DELAY_MINUTES, MULTI_SEGMENT, SWEEP_ON_START,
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
  String multiSegment() { return MULTI_SKIP.equals(get(MULTI_SEGMENT, MULTI_PARTS)) ? MULTI_SKIP : MULTI_PARTS; }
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
      case ARCHIVE_TV: case ARCHIVE_MOVIES: case SWEEP_ON_START:
        return sage.SageTVPlugin.CONFIG_BOOL;
      case DELAY_MINUTES:
        return sage.SageTVPlugin.CONFIG_INTEGER;
      case MULTI_SEGMENT:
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

  static String label(String key) {
    switch (key) {
      case ENABLED: return "Enabled";
      case DRY_RUN: return "Dry run (log only, move nothing)";
      case TV_ROOT: return "TV library folder";
      case MOVIE_ROOT: return "Movie library folder";
      case HANDLE_FAVORITES: return "Relocate favorite recordings";
      case HANDLE_MANUAL: return "Relocate manual recordings";
      case HANDLE_OTHER: return "Relocate other recordings (intelligent, live TV)";
      case ARCHIVE_TV: return "Archive relocated TV episodes";
      case ARCHIVE_MOVIES: return "Archive relocated movies";
      case DELAY_MINUTES: return "Delay after recording completes (minutes)";
      case MULTI_SEGMENT: return "Multi-segment recordings";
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
      case DRY_RUN: return "When on, Librarian only logs what it would do. Turn off once the folders and mappings are right.";
      case TV_ROOT: return "Root of the Emby/Plex TV library, as seen by SageTV. Episodes go to <root>/Show/Season NN/Show - SnnEnn - Episode.ext. Must not be a SageTV recording directory.";
      case MOVIE_ROOT: return "Root of the Emby/Plex movie library, as seen by SageTV. Movies go to <root>/Title (Year)/Title (Year).ext.";
      case HANDLE_OTHER: return "Recordings that are neither favorites nor manual recordings. Usually left off.";
      case ARCHIVE_TV: case ARCHIVE_MOVIES: return "Marks relocated files as archived: never auto-deleted and exempt from keep-at-most. Note SageTV turns an un-archived recording into a manual recording, so this is effectively one-way.";
      case MULTI_SEGMENT: return "Recordings SageTV split into several files (tuner halt, restart): 'parts' relocates them as '... - pt1', '... - pt2' (Plex stacks them; Emby shows them as versions of one episode); 'skip' leaves them in the recording folder.";
      case DELAY_MINUTES: return "Wait this long after a recording completes before relocating it (e.g. to let comskip finish).";
      case SWEEP_ON_START: return "At startup, queue every completed recording still sitting in a recording directory that matches the rules above.";
      case EMBY_URL: return "e.g. http://emby:8096 - leave empty to disable Emby notifications.";
      case EMBY_PATH_MAP: return "SageTV path=Emby path pairs separated by ';', e.g. /var/media/TV=/data/tvshows;/var/media/Movies=/data/movies. Empty if both see the same paths.";
      case PLEX_URL: return "e.g. http://plex:32400 - leave empty to disable Plex notifications.";
      case PLEX_PATH_MAP: return "SageTV path=Plex path pairs separated by ';', e.g. /var/media/TV=/tv;/var/media/Movies=/movies.";
      case PROCESS_NOW: return "Queue all matching completed recordings now (respects dry run).";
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
