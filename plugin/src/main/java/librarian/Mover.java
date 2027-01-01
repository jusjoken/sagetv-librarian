package librarian;

import java.io.File;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

/** Puts a copy (or hard link) of a recording at its destination without ever touching the source. */
final class Mover {
  static final String[] SIDECAR_EXTENSIONS = {
    ".properties", ".edl", ".txt", ".log", ".logo.txt", ".srt", ".vtt", ".sub", ".idx", ".ass",
    ".jpg", ".png", ".nfo", ".xml"
  };

  enum Method { HARDLINK, COPY, REUSED }

  /** True if destination is a leftover from an earlier, interrupted attempt for this source. */
  static boolean alreadyPlaced(File source, File destination) {
    if (!destination.isFile()) return false;
    try {
      if (Files.isSameFile(source.toPath(), destination.toPath())) return true;
    } catch (IOException e) {
      return false;
    }
    return destination.length() == source.length() && destination.length() > 0;
  }

  /** Creates destination from source (or reuses a complete leftover). Returns how. */
  static Method place(File source, File destination) throws IOException {
    if (alreadyPlaced(source, destination)) {
      Log.info("reusing file from an earlier attempt: " + destination);
      return Method.REUSED;
    }
    if (destination.exists()) throw new IOException("Destination already exists: " + destination);
    File dir = destination.getParentFile();
    if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) {
      throw new IOException("Cannot create " + dir);
    }
    Path src = source.toPath();
    Path dst = destination.toPath();
    try {
      Files.createLink(dst, src);
      if (Files.size(dst) == Files.size(src)) return Method.HARDLINK;
      Files.deleteIfExists(dst);
    } catch (UnsupportedOperationException | FileSystemException e) {
      // different filesystem or links unsupported: fall through to copy
    }
    Path partial = dst.resolveSibling("." + dst.getFileName() + ".partial");
    Files.deleteIfExists(partial);
    try {
      Files.copy(src, partial, StandardCopyOption.COPY_ATTRIBUTES);
      try (FileChannel ch = FileChannel.open(partial, StandardOpenOption.WRITE)) {
        ch.force(true);
      }
      if (Files.size(partial) != Files.size(src)) {
        throw new IOException("Size mismatch after copy: " + Files.size(partial) + " != " + Files.size(src));
      }
      Files.move(partial, dst, StandardCopyOption.ATOMIC_MOVE);
      return Method.COPY;
    } catch (IOException e) {
      try { Files.deleteIfExists(partial); } catch (IOException ignored) { }
      throw e;
    }
  }

  /** Sidecar files that belong to source: "name.ext.sfx" and "name.sfx" forms. */
  static List<File[]> sidecars(File source, File destination) {
    List<File[]> result = new ArrayList<>();
    String srcName = source.getName();
    String dstName = destination.getName();
    String srcBase = stripExtension(srcName);
    String dstBase = stripExtension(dstName);
    for (String sfx : SIDECAR_EXTENSIONS) {
      File a = new File(source.getParentFile(), srcName + sfx);
      if (a.isFile()) result.add(new File[] { a, new File(destination.getParentFile(), dstName + sfx) });
      File b = new File(source.getParentFile(), srcBase + sfx);
      if (b.isFile() && !b.equals(source)) result.add(new File[] { b, new File(destination.getParentFile(), dstBase + sfx) });
    }
    return result;
  }

  /** Moves a sidecar; falls back to copy+delete across filesystems. Never overwrites. */
  static boolean moveSidecar(File from, File to) {
    if (to.exists()) {
      Log.warn("sidecar already exists, leaving source in place: " + to);
      return false;
    }
    try {
      try {
        Files.move(from.toPath(), to.toPath(), StandardCopyOption.ATOMIC_MOVE);
      } catch (IOException e) {
        Files.copy(from.toPath(), to.toPath(), StandardCopyOption.COPY_ATTRIBUTES);
        Files.delete(from.toPath());
      }
      return true;
    } catch (IOException e) {
      Log.error("could not move sidecar " + from + " -> " + to, e);
      return false;
    }
  }

  static void removeQuietly(File f) {
    if (f != null && f.exists() && !f.delete()) Log.warn("could not remove " + f);
  }

  /** Removes now-empty folders between child and stopAt (exclusive). */
  static void pruneEmptyDirs(File child, File stopAt) {
    File d = child.getParentFile();
    while (d != null && !d.equals(stopAt) && d.isDirectory()) {
      String[] names = d.list();
      if (names == null || names.length > 0) return;
      if (!d.delete()) return;
      d = d.getParentFile();
    }
  }

  private static String stripExtension(String name) {
    int dot = name.lastIndexOf('.');
    return dot > 0 ? name.substring(0, dot) : name;
  }
}
