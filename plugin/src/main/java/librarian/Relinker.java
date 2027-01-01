package librarian;

import java.io.File;
import java.lang.reflect.Field;

/**
 * Points a SageTV MediaFile at its relocated file. Uses the same core call Favorite auto-conversion
 * uses (MediaFile.setFiles), plus a private-field write for the directory used in disk-space accounting.
 */
final class Relinker {
  private static final Field VIDEO_DIRECTORY = lookup();

  private static Field lookup() {
    try {
      Field f = sage.MediaFile.class.getDeclaredField("videoDirectory");
      f.setAccessible(true);
      return f;
    } catch (ReflectiveOperationException | RuntimeException e) {
      Log.error("MediaFile.videoDirectory is not accessible; disk-space accounting will only be corrected at the next restart", e);
      return null;
    }
  }

  static boolean available() {
    return VIDEO_DIRECTORY != null;
  }

  /**
   * Swaps the MediaFile's segments for destinations (same count). On success SageTV renames the old file to
   * .delete and removes it. Returns false (and restores the directory field) if the core refused.
   */
  static boolean relink(sage.MediaFile mf, File[] destinations) {
    String previousDir = mf.getVideoDirectory();
    setVideoDirectory(mf, destinations[0].getParentFile().getAbsolutePath());
    boolean ok;
    try {
      ok = mf.setFiles(destinations.clone());
    } catch (RuntimeException e) {
      Log.error("setFiles threw", e);
      ok = false;
    }
    if (!ok) setVideoDirectory(mf, previousDir);
    return ok;
  }

  private static void setVideoDirectory(sage.MediaFile mf, String dir) {
    if (VIDEO_DIRECTORY == null || dir == null) return;
    try {
      VIDEO_DIRECTORY.set(mf, dir.intern());
    } catch (IllegalAccessException | RuntimeException e) {
      Log.error("could not set videoDirectory", e);
    }
  }
}
