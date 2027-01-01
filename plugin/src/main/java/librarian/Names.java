package librarian;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.regex.Pattern;

/** Builds Emby/Plex-style folder and file names. Pure functions, no SageTV dependency. */
final class Names {
  private Names() {}

  private static final Pattern ILLEGAL = Pattern.compile("[\\\\/:*?\"<>|]");
  private static final Pattern CONTROL = Pattern.compile("\\p{Cntrl}+");
  private static final Pattern MULTI_SPACE = Pattern.compile("\\s{2,}");
  private static final Pattern RESERVED = Pattern.compile("(?i)^(con|prn|aux|nul|com[1-9]|lpt[1-9])$");
  private static final Pattern YEAR_SUFFIX = Pattern.compile("\\s*\\((19|20)\\d{2}\\)\\s*$");
  private static final Pattern ID_TAG = Pattern.compile("\\s*[\\[{](tvdb|tmdb|imdb)[-=]?\\s*[^\\]}]*[\\]}]\\s*", Pattern.CASE_INSENSITIVE);

  /** Makes a string safe as a single path component on Windows and POSIX. */
  static String sanitize(String s) {
    if (s == null) return "";
    String out = s.replaceAll("\\s*:\\s*", " - ").replaceAll("\\s*/\\s*", " - ");
    out = ILLEGAL.matcher(out).replaceAll("");
    out = CONTROL.matcher(out).replaceAll(" ");
    out = out.replace('\u00a0', ' ');
    out = MULTI_SPACE.matcher(out).replaceAll(" ").trim();
    while (out.endsWith(".")) out = out.substring(0, out.length() - 1).trim();
    if (RESERVED.matcher(out).matches()) out = out + "_";
    return out;
  }

  /** Title used to compare folder names: lower case, no year/id suffix, no punctuation noise. */
  static String folderKey(String folderName) {
    String k = ID_TAG.matcher(folderName).replaceAll(" ");
    k = YEAR_SUFFIX.matcher(k).replaceAll("");
    k = sanitize(k).toLowerCase(Locale.ROOT);
    k = k.replace("&", "and").replaceAll("[^a-z0-9]+", " ").trim();
    return k;
  }

  /** Finds an existing show folder in root whose name means the same title, else null. */
  static File findExistingFolder(File root, String title) {
    if (root == null || !root.isDirectory()) return null;
    String want = folderKey(title);
    if (want.isEmpty()) return null;
    File[] dirs = root.listFiles(File::isDirectory);
    if (dirs == null) return null;
    File exact = null, loose = null;
    for (File d : dirs) {
      if (d.getName().equalsIgnoreCase(sanitize(title))) exact = d;
      else if (loose == null && folderKey(d.getName()).equals(want)) loose = d;
    }
    return exact != null ? exact : loose;
  }

  static String showFolderName(String title, String year) {
    String t = sanitize(title);
    return year != null && year.matches("\\d{4}") ? t + " (" + year + ")" : t;
  }

  static String movieFolderName(String title, String year) {
    return showFolderName(title, year);
  }

  static String seasonFolderName(int season) {
    return season == 0 ? "Specials" : String.format(Locale.ROOT, "Season %02d", season);
  }

  static String seasonFolderNameForDate(long millis) {
    return "Season " + new SimpleDateFormat("yyyy", Locale.ROOT).format(new Date(millis));
  }

  static String episodeFileName(String showTitle, int season, int episode, String episodeTitle, String ext) {
    StringBuilder sb = new StringBuilder(sanitize(showTitle));
    sb.append(String.format(Locale.ROOT, " - S%02dE%02d", season, episode));
    String ep = sanitize(episodeTitle);
    if (!ep.isEmpty()) sb.append(" - ").append(ep);
    return sb.append(ext).toString();
  }

  static String datedEpisodeFileName(String showTitle, long millis, String episodeTitle, String ext) {
    StringBuilder sb = new StringBuilder(sanitize(showTitle));
    sb.append(" - ").append(new SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(new Date(millis)));
    String ep = sanitize(episodeTitle);
    if (!ep.isEmpty()) sb.append(" - ").append(ep);
    return sb.append(ext).toString();
  }

  static String movieFileName(String title, String year, String ext) {
    return movieFolderName(title, year) + ext;
  }

  private static final long YEAR_1900 = -2208988800000L;

  /**
   * False for the values guide importers use for "unknown": 0 or within two days of the epoch, and
   * anything before 1900 (XMLTV imports have produced year 0001).
   */
  static boolean isRealDate(long millis) {
    return Math.abs(millis) > 2L * 24 * 3600 * 1000 && millis > YEAR_1900;
  }

  /** A four-digit year from 1900 on; anything else (empty, "0001", "1970" placeholders) is "". */
  static String plausibleYear(String year) {
    if (year == null) return "";
    String y = year.trim();
    if (!y.matches("\\d{4}") || Integer.parseInt(y) < 1900) return "";
    return y;
  }

  /** ".ts", ".mpg", ... including the dot; empty if none. */
  static String extension(File f) {
    String n = f.getName();
    int dot = n.lastIndexOf('.');
    return dot > 0 ? n.substring(dot).toLowerCase(Locale.ROOT) : "";
  }

  /** Inserts a suffix before the extension: "a.ts" + " - 123" -> "a - 123.ts". */
  static String withSuffix(String fileName, String suffix) {
    int dot = fileName.lastIndexOf('.');
    return dot > 0 ? fileName.substring(0, dot) + suffix + fileName.substring(dot) : fileName + suffix;
  }
}
