package librarian;

/** Thin wrapper around the SageTV API (sage.SageTV.api) so the rest of the code stays readable. */
final class Sage {
  private Sage() {}

  static Object call(String name, Object... args) {
    try {
      return sage.SageTV.api(name, args);
    } catch (java.lang.reflect.InvocationTargetException e) {
      Throwable cause = e.getCause() != null ? e.getCause() : e;
      throw new RuntimeException("SageTV API " + name + " failed: " + cause, cause);
    }
  }

  static boolean bool(String name, Object... args) {
    return Boolean.TRUE.equals(call(name, args));
  }

  static int integer(String name, Object... args) {
    Object r = call(name, args);
    return r instanceof Number ? ((Number) r).intValue() : 0;
  }

  static long longValue(String name, Object... args) {
    Object r = call(name, args);
    return r instanceof Number ? ((Number) r).longValue() : 0L;
  }

  static String string(String name, Object... args) {
    Object r = call(name, args);
    return r == null ? "" : r.toString();
  }
}
