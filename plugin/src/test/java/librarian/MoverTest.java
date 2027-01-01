package librarian;

import static org.junit.Assert.*;

import java.io.File;
import java.nio.file.Files;
import java.util.List;
import org.junit.Test;

public class MoverTest {
  @Test
  public void placesByHardLinkOnSameFilesystemAndKeepsSource() throws Exception {
    File root = Files.createTempDirectory("librarian-mover").toFile();
    try {
      File src = new File(root, "rec/Show-1-0.ts");
      src.getParentFile().mkdirs();
      Files.write(src.toPath(), new byte[] { 1, 2, 3, 4 });
      File dst = new File(root, "lib/Show/Season 01/Show - S01E01.ts");
      Mover.Method how = Mover.place(src, dst);
      assertEquals(Mover.Method.HARDLINK, how);
      assertTrue(src.isFile());
      assertArrayEquals(new byte[] { 1, 2, 3, 4 }, Files.readAllBytes(dst.toPath()));
      assertFalse(new File(dst.getParentFile(), "." + dst.getName() + ".partial").exists());
      Mover.pruneEmptyDirs(dst, new File(root, "lib"));
      assertTrue(dst.getParentFile().isDirectory());
    } finally {
      deleteTree(root);
    }
  }

  @Test
  public void findsAndMovesSidecarsInBothNamingStyles() throws Exception {
    File root = Files.createTempDirectory("librarian-sidecar").toFile();
    try {
      File src = new File(root, "rec/Show-1-0.ts");
      src.getParentFile().mkdirs();
      Files.write(src.toPath(), new byte[] { 1 });
      Files.write(new File(root, "rec/Show-1-0.ts.properties").toPath(), "a=b".getBytes());
      Files.write(new File(root, "rec/Show-1-0.edl").toPath(), "0 1 0".getBytes());
      Files.write(new File(root, "rec/Other-2-0.edl").toPath(), "x".getBytes());
      File dst = new File(root, "lib/Show - S01E01.ts");
      dst.getParentFile().mkdirs();
      List<File[]> pairs = Mover.sidecars(src, dst);
      assertEquals(2, pairs.size());
      for (File[] p : pairs) assertTrue(Mover.moveSidecar(p[0], p[1]));
      assertTrue(new File(root, "lib/Show - S01E01.ts.properties").isFile());
      assertTrue(new File(root, "lib/Show - S01E01.edl").isFile());
      assertFalse(new File(root, "rec/Show-1-0.edl").exists());
      assertTrue(new File(root, "rec/Other-2-0.edl").exists());
    } finally {
      deleteTree(root);
    }
  }

  @Test
  public void reusesLeftoverFromInterruptedAttemptAndRefusesForeignFiles() throws Exception {
    File root = Files.createTempDirectory("librarian-resume").toFile();
    try {
      File src = new File(root, "rec/Show-1-0.ts");
      src.getParentFile().mkdirs();
      Files.write(src.toPath(), new byte[] { 1, 2, 3, 4, 5 });
      File dst = new File(root, "lib/Show - S01E01.ts");
      dst.getParentFile().mkdirs();
      Files.copy(src.toPath(), dst.toPath());
      assertTrue(Mover.alreadyPlaced(src, dst));
      assertEquals(Mover.Method.REUSED, Mover.place(src, dst));
      Files.write(dst.toPath(), new byte[] { 9 });
      assertFalse(Mover.alreadyPlaced(src, dst));
      try {
        Mover.place(src, dst);
        fail("must not overwrite a foreign file");
      } catch (java.io.IOException expected) {
        // ok
      }
    } finally {
      deleteTree(root);
    }
  }

  private static void deleteTree(File f) {
    File[] kids = f.listFiles();
    if (kids != null) for (File k : kids) deleteTree(k);
    f.delete();
  }
}
