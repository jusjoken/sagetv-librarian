package librarian;

import java.io.File;
import java.lang.reflect.Method;

/** Reasons to postpone a recording because another tool is still working on it. */
final class Coexistence {
  private Coexistence() {}

  private static final Method CD_IS_COMSKIPPING = lookupCommercialDetector();

  private static Method lookupCommercialDetector() {
    try {
      Class<?> api = Class.forName("tmiranda.cd.api");
      Method m = api.getMethod("IsThisMediaFileComskipping", Object.class);
      Log.info("Commercial Detector found; will wait for its comskip jobs");
      return m;
    } catch (ClassNotFoundException e) {
      return null;
    } catch (ReflectiveOperationException | RuntimeException e) {
      Log.warn("Commercial Detector present but its API is not usable: " + e);
      return null;
    }
  }

  /** Null if the recording may be relocated now, otherwise why it should wait. */
  static String waitReason(sage.MediaFile mf, File[] files, long settleMillis) {
    if (CD_IS_COMSKIPPING != null) {
      try {
        if (Boolean.TRUE.equals(CD_IS_COMSKIPPING.invoke(null, mf))) return "Commercial Detector is running or has queued comskip for it";
      } catch (ReflectiveOperationException | RuntimeException e) {
        Log.warn("Commercial Detector check failed: " + e);
      }
    }
    if (settleMillis > 0) {
      long now = System.currentTimeMillis();
      for (File f : files) {
        for (File[] pair : Mover.sidecars(f, f)) {
          long age = now - pair[0].lastModified();
          if (age < settleMillis) return pair[0].getName() + " changed " + (age / 1000) + " s ago";
        }
      }
    }
    return null;
  }
}
