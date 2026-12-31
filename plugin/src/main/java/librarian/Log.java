package librarian;

import java.util.Date;

/** Logs to SageTV's server log (System.out ends up in sagetv_0.txt). */
final class Log {
  private Log() {}

  static void info(String msg) {
    System.out.println("[Librarian] " + msg);
  }

  static void warn(String msg) {
    System.out.println("[Librarian] WARNING: " + msg);
  }

  static void error(String msg, Throwable t) {
    System.out.println("[Librarian] ERROR: " + msg + (t == null ? "" : " - " + t));
    if (t != null) t.printStackTrace(System.out);
  }

  static String now() {
    return new Date().toString();
  }
}
