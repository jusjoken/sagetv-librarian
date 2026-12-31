package librarian;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** Ordered prefix rewrites "sagePath=otherPath;..." used to translate paths for Emby/Plex. */
final class PathMap {
  private final List<String[]> pairs = new ArrayList<>();

  static PathMap parse(String spec) {
    PathMap map = new PathMap();
    if (spec == null) return map;
    for (String entry : spec.split(";")) {
      int eq = entry.indexOf('=');
      if (eq <= 0) continue;
      String from = entry.substring(0, eq).trim();
      String to = entry.substring(eq + 1).trim();
      if (!from.isEmpty() && !to.isEmpty()) map.pairs.add(new String[] { from, to });
    }
    return map;
  }

  boolean isEmpty() {
    return pairs.isEmpty();
  }

  /** Longest matching prefix wins; separators in the remainder are normalised to the target style. */
  String map(String path) {
    String[] best = null;
    for (String[] p : pairs) {
      if (matchesPrefix(path, p[0]) && (best == null || p[0].length() > best[0].length())) best = p;
    }
    if (best == null) return path;
    String rest = path.substring(best[0].length());
    boolean targetWindows = best[1].indexOf('\\') >= 0 || best[1].matches("^[A-Za-z]:.*");
    rest = targetWindows ? rest.replace('/', '\\') : rest.replace('\\', '/');
    String to = best[1];
    boolean toEndsSep = to.endsWith("/") || to.endsWith("\\");
    boolean restStartsSep = rest.startsWith("/") || rest.startsWith("\\");
    if (toEndsSep && restStartsSep) rest = rest.substring(1);
    else if (!toEndsSep && !restStartsSep && !rest.isEmpty()) rest = (targetWindows ? "\\" : "/") + rest;
    return to + rest;
  }

  private static boolean matchesPrefix(String path, String prefix) {
    if (!path.startsWith(prefix)) return false;
    if (path.length() == prefix.length()) return true;
    if (prefix.endsWith("/") || prefix.endsWith("\\")) return true;
    char c = path.charAt(prefix.length());
    return c == '/' || c == '\\';
  }

  static boolean isSameOrUnder(File candidate, File ancestor) {
    try {
      File c = candidate.getCanonicalFile();
      File a = ancestor.getCanonicalFile();
      while (c != null) {
        if (c.equals(a)) return true;
        c = c.getParentFile();
      }
    } catch (java.io.IOException e) {
      // fall through
    }
    return false;
  }
}
