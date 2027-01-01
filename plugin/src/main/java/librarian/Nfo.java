package librarian;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Writes Kodi-style .nfo files that Emby and Plex (NFO agents) can read. */
final class Nfo {
  private Nfo() {}

  /** Metadata needed for an NFO; filled from SageTV by the caller so this class stays testable. */
  static final class Info {
    String showTitle = "";
    String episodeTitle = "";
    String plot = "";
    int season;
    int episode;
    long airedMillis;
    long premieredMillis;
    String year = "";
    int runtimeMinutes;
    String externalId = "";
    String tvdbId = "";
    List<String> genres = java.util.Collections.emptyList();
    List<String> actors = java.util.Collections.emptyList();
    boolean movie;
  }

  /** Writes <video>.nfo next to the first destination file and tvshow.nfo in the show folder if missing. */
  static void write(File[] destinations, Info info) {
    File video = destinations[0];
    String name = video.getName();
    int dot = name.lastIndexOf('.');
    File nfo = new File(video.getParentFile(), (dot > 0 ? name.substring(0, dot) : name) + ".nfo");
    try {
      Files.write(nfo.toPath(), (info.movie ? movie(info) : episode(info)).getBytes(StandardCharsets.UTF_8));
      if (!info.movie) {
        File showDir = video.getParentFile().getParentFile();
        File tvshow = new File(showDir, "tvshow.nfo");
        if (showDir != null && !tvshow.exists()) Files.write(tvshow.toPath(), tvshow(info).getBytes(StandardCharsets.UTF_8));
      }
    } catch (IOException e) {
      Log.error("could not write NFO " + nfo, e);
    }
  }

  static String episode(Info i) {
    StringBuilder sb = header("episodedetails");
    tag(sb, "title", i.episodeTitle.isEmpty() ? datedTitle(i) : i.episodeTitle);
    tag(sb, "showtitle", i.showTitle);
    if (i.season > 0 || i.episode > 0) {
      tag(sb, "season", String.valueOf(i.season));
      tag(sb, "episode", String.valueOf(i.episode));
    }
    if (i.airedMillis > 0) tag(sb, "aired", date(i.airedMillis));
    tag(sb, "plot", i.plot);
    if (i.runtimeMinutes > 0) tag(sb, "runtime", String.valueOf(i.runtimeMinutes));
    uniqueIds(sb, i);
    people(sb, i);
    return sb.append("</episodedetails>\n").toString();
  }

  static String tvshow(Info i) {
    StringBuilder sb = header("tvshow");
    tag(sb, "title", i.showTitle);
    if (i.premieredMillis > 0) tag(sb, "premiered", date(i.premieredMillis));
    if (!i.tvdbId.isEmpty()) sb.append("  <uniqueid type=\"tvdb\" default=\"true\">").append(esc(i.tvdbId)).append("</uniqueid>\n");
    for (String g : i.genres) tag(sb, "genre", g);
    return sb.append("</tvshow>\n").toString();
  }

  static String movie(Info i) {
    StringBuilder sb = header("movie");
    tag(sb, "title", i.showTitle);
    if (!i.year.isEmpty()) tag(sb, "year", i.year);
    tag(sb, "plot", i.plot);
    if (i.runtimeMinutes > 0) tag(sb, "runtime", String.valueOf(i.runtimeMinutes));
    uniqueIds(sb, i);
    for (String g : i.genres) tag(sb, "genre", g);
    people(sb, i);
    return sb.append("</movie>\n").toString();
  }

  private static String datedTitle(Info i) {
    return i.airedMillis > 0 ? date(i.airedMillis) : i.showTitle;
  }

  private static void uniqueIds(StringBuilder sb, Info i) {
    if (!i.externalId.isEmpty()) sb.append("  <uniqueid type=\"sagetv\">").append(esc(i.externalId)).append("</uniqueid>\n");
  }

  private static void people(StringBuilder sb, Info i) {
    for (String a : i.actors) {
      sb.append("  <actor>\n    <name>").append(esc(a)).append("</name>\n  </actor>\n");
    }
  }

  private static StringBuilder header(String root) {
    return new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n<").append(root).append(">\n");
  }

  private static void tag(StringBuilder sb, String name, String value) {
    if (value == null || value.isEmpty()) return;
    sb.append("  <").append(name).append('>').append(esc(value)).append("</").append(name).append(">\n");
  }

  static String date(long millis) {
    return new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date(millis));
  }

  static String esc(String s) {
    StringBuilder sb = new StringBuilder(s.length());
    for (char c : s.toCharArray()) {
      switch (c) {
        case '&': sb.append("&amp;"); break;
        case '<': sb.append("&lt;"); break;
        case '>': sb.append("&gt;"); break;
        case '"': sb.append("&quot;"); break;
        default:
          if (c >= 0x20 || c == '\n' || c == '\t') sb.append(c);
      }
    }
    return sb.toString();
  }
}
