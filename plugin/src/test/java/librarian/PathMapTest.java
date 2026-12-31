package librarian;

import static org.junit.Assert.*;

import org.junit.Test;

public class PathMapTest {
  @Test
  public void rewritesLongestPrefix() {
    PathMap m = PathMap.parse("/var/media=/data;/var/media/TV=/data/tvshows; /var/media/Movies = /movies ;bad");
    assertEquals("/data/tvshows/Show/Season 01/x.ts", m.map("/var/media/TV/Show/Season 01/x.ts"));
    assertEquals("/movies/Title (2001)/Title (2001).ts", m.map("/var/media/Movies/Title (2001)/Title (2001).ts"));
    assertEquals("/data/other/x.ts", m.map("/var/media/other/x.ts"));
    assertEquals("/var/mediaext/x.ts", m.map("/var/mediaext/x.ts"));
    assertEquals("/data/tvshows", m.map("/var/media/TV"));
  }

  @Test
  public void convertsSeparatorsForWindowsTargets() {
    PathMap m = PathMap.parse("/var/media/TV=\\\\nas\\Series");
    assertEquals("\\\\nas\\Series\\Show\\Season 01\\x.ts", m.map("/var/media/TV/Show/Season 01/x.ts"));
    PathMap back = PathMap.parse("D:\\Series=/tv");
    assertEquals("/tv/Show/x.ts", back.map("D:\\Series\\Show\\x.ts"));
  }

  @Test
  public void emptyMapIsIdentity() {
    assertTrue(PathMap.parse("").isEmpty());
    assertEquals("/a/b", PathMap.parse(null).map("/a/b"));
  }
}
