package librarian;

import java.io.File;

/** Applies the rules to a recording and computes its destination. */
final class Planner {
  private final Config config;

  Planner(Config config) {
    this.config = config;
  }

  /** Collects guide metadata for NFO files; tolerant of missing fields. */
  Nfo.Info info(sage.MediaFile mf, Plan plan) {
    Nfo.Info i = new Nfo.Info();
    Object airing = Sage.call("GetMediaFileAiring", mf);
    i.movie = plan.kind == Plan.Kind.MOVIE;
    i.showTitle = Sage.string("GetShowTitle", airing);
    i.episodeTitle = Sage.string("GetShowEpisode", airing);
    i.plot = Sage.string("GetShowDescription", airing);
    i.season = Sage.integer("GetShowSeasonNumber", airing);
    i.episode = Sage.integer("GetShowEpisodeNumber", airing);
    i.airedMillis = Sage.longValue("GetOriginalAiringDate", airing);
    if (!Names.isRealDate(i.airedMillis)) i.airedMillis = Sage.longValue("GetAiringStartTime", airing);
    i.year = Names.plausibleYear(Sage.string("GetShowYear", airing));
    if ("1970".equals(i.year) && !Names.isRealDate(Sage.longValue("GetOriginalAiringDate", airing))) i.year = "";
    i.runtimeMinutes = (int) (Sage.longValue("GetAiringDuration", airing) / 60000L);
    i.externalId = Sage.string("GetShowExternalID", airing);
    i.genres = new java.util.ArrayList<>();
    Object cats = Sage.call("GetShowCategoriesList", airing);
    if (cats instanceof Object[]) for (Object c : (Object[]) cats) if (c != null && !c.toString().isEmpty()) i.genres.add(c.toString());
    i.actors = new java.util.ArrayList<>();
    Object people = Sage.call("GetPeopleListInShowInRole", airing, "Actor");
    if (people instanceof Object[]) for (Object p : (Object[]) people) if (p != null) i.actors.add(p.toString());
    i.tvdbId = tvdbIdFromSidecar(plan.destinations[0]);
    return i;
  }

  /** Phoenix/BMT sidecars carry MediaProviderID=tvdb + MediaProviderDataID=<series id>. */
  private static String tvdbIdFromSidecar(File video) {
    File props = new File(video.getPath() + ".properties");
    if (!props.isFile()) return "";
    try (java.io.InputStream in = new java.io.FileInputStream(props)) {
      java.util.Properties p = new java.util.Properties();
      p.load(in);
      if ("tvdb".equalsIgnoreCase(p.getProperty("MediaProviderID", ""))) return p.getProperty("MediaProviderDataID", "").trim();
    } catch (java.io.IOException e) {
      // ignore
    }
    return "";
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
    String year = Names.plausibleYear(Sage.string("GetShowYear", show));
    long oad = Sage.longValue("GetOriginalAiringDate", show);
    // Some guide importers (XMLTV) hand SageTV an epoch-zero air date and a derived year of 1970.
    if (!Names.isRealDate(oad)) {
      oad = 0;
      if ("1970".equals(year)) year = "";
    }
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
        long when = oad != 0 ? oad : Sage.longValue("GetAiringStartTime", airing);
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
