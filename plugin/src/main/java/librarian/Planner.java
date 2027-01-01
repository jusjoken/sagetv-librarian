package librarian;

import java.io.File;

/** Applies the rules to a recording and computes its destination. */
final class Planner {
  private final Config config;

  Planner(Config config) {
    this.config = config;
  }

  Plan plan(sage.MediaFile mf) throws Skip {
    if (!Sage.bool("IsTVFile", mf)) throw new Skip("not a TV recording");
    if (Sage.bool("IsFileCurrentlyRecording", mf)) throw new Skip("still recording");
    File[] files = mf.getFiles();
    if (files == null || files.length == 0) throw new Skip("no files");
    if (files.length > 1 && Config.MULTI_SKIP.equals(config.multiSegment())) {
      throw new Skip("multi-segment recording (" + files.length + " segments); policy is skip");
    }
    File source = files[0];
    for (File f : files) if (!f.isFile()) throw new Skip("source file missing: " + f);

    Object airing = Sage.call("GetMediaFileAiring", mf);
    Object show = airing; // Show API functions accept an Airing
    boolean isMovie = Sage.bool("IsMovie", show);
    boolean favorite = Sage.bool("IsFavorite", airing);
    boolean manual = Sage.bool("IsManualRecord", airing);

    if (favorite) {
      Object fav = Sage.call("GetFavoriteForAiring", airing);
      if (fav != null && !Sage.string("GetFavoriteAutomaticConversionFormat", fav).isEmpty()) {
        throw new Skip("favorite has automatic conversion configured; leaving it to SageTV");
      }
    }

    String rootPath;
    boolean archive;
    Plan.Kind kind;
    if (isMovie) {
      rootPath = config.movieRoot();
      archive = config.archiveMovies();
      kind = Plan.Kind.MOVIE;
      if (rootPath.isEmpty()) throw new Skip("movie, but no movie library folder configured");
    } else {
      if (favorite && !config.handleFavorites()) throw new Skip("favorite recordings are not relocated");
      if (!favorite && manual && !config.handleManual()) throw new Skip("manual recordings are not relocated");
      if (!favorite && !manual && !config.handleOther()) throw new Skip("neither favorite nor manual; other recordings are not relocated");
      rootPath = config.tvRoot();
      archive = config.archiveTv();
      kind = Plan.Kind.TV;
      if (rootPath.isEmpty()) throw new Skip("no TV library folder configured");
    }
    File root = new File(rootPath);
    if (!root.isDirectory()) throw new Skip("library folder does not exist: " + root);
    if (PathMap.isSameOrUnder(source, root)) throw new Skip("already inside the library folder");

    String title = Sage.string("GetShowTitle", show);
    if (title.trim().isEmpty()) title = Sage.string("GetAiringTitle", airing);
    if (Names.sanitize(title).isEmpty()) throw new Skip("recording has no usable title");
    String year = Sage.string("GetShowYear", show).trim();
    String ext = Names.extension(source);

    File dest;
    if (kind == Plan.Kind.MOVIE) {
      File folder = new File(root, Names.movieFolderName(title, year));
      dest = new File(folder, Names.movieFileName(title, year, ext));
    } else {
      File showFolder = Names.findExistingFolder(root, title);
      if (showFolder == null) showFolder = new File(root, Names.showFolderName(title, year));
      int season = Sage.integer("GetShowSeasonNumber", show);
      int episode = Sage.integer("GetShowEpisodeNumber", show);
      String episodeTitle = Sage.string("GetShowEpisode", show);
      if (season > 0 && episode > 0) {
        dest = new File(new File(showFolder, Names.seasonFolderName(season)),
            Names.episodeFileName(title, season, episode, episodeTitle, ext));
      } else {
        long when = Sage.longValue("GetOriginalAiringDate", show);
        if (when <= 0) when = Sage.longValue("GetAiringStartTime", airing);
        dest = new File(new File(showFolder, Names.seasonFolderNameForDate(when)),
            Names.datedEpisodeFileName(title, when, episodeTitle, ext));
      }
    }
    File[] dests = new File[files.length];
    for (int attempt = 0; attempt < 2; attempt++) {
      boolean clash = false;
      for (int i = 0; i < files.length; i++) {
        String name = files.length == 1 ? dest.getName() : Names.withSuffix(dest.getName(), " - pt" + (i + 1));
        dests[i] = new File(dest.getParentFile(), name);
        clash |= dests[i].exists() && !Mover.alreadyPlaced(files[i], dests[i]);
      }
      if (!clash) return new Plan(kind, files, dests, archive);
      if (attempt == 0) {
        int airingId = Sage.integer("GetAiringID", airing);
        dest = new File(dest.getParentFile(), Names.withSuffix(dest.getName(), " - " + airingId));
      }
    }
    throw new Skip("destination already exists: " + dests[0]);
  }
}
