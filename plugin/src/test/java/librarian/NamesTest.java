package librarian;

import static org.junit.Assert.*;

import java.io.File;
import java.nio.file.Files;
import java.util.TimeZone;
import org.junit.Test;

public class NamesTest {
  @Test
  public void sanitizesPathComponents() {
    assertEquals("Whats Up - Doc", Names.sanitize("What's Up: Doc?".replace("'", "")));
    assertEquals("The Librarian III - The Curse", Names.sanitize("The Librarian III: The Curse"));
    assertEquals("Face - Off", Names.sanitize("Face/Off"));
    assertEquals("A - B", Names.sanitize("A/B\\"));
    assertEquals("Title", Names.sanitize("  Title...  "));
    assertEquals("CON_", Names.sanitize("CON"));
    assertEquals("a b", Names.sanitize("a\t\tb"));
  }

  @Test
  public void buildsEmbyPlexNames() {
    assertEquals("The Office (US) (2005)", Names.showFolderName("The Office (US)", "2005"));
    assertEquals("The Office (US)", Names.showFolderName("The Office (US)", ""));
    assertEquals("Season 03", Names.seasonFolderName(3));
    assertEquals("Specials", Names.seasonFolderName(0));
    assertEquals("The Andy Griffith Show - S03E16 - Man in a Hurry.ts",
        Names.episodeFileName("The Andy Griffith Show", 3, 16, "Man in a Hurry", ".ts"));
    assertEquals("Show - S01E02.mpg", Names.episodeFileName("Show", 1, 2, "", ".mpg"));
    assertEquals("Look Who's Talking (1989)/Look Who's Talking (1989).ts",
        Names.movieFolderName("Look Who's Talking", "1989") + "/" + Names.movieFileName("Look Who's Talking", "1989", ".ts"));
    assertEquals("a - 123.ts", Names.withSuffix("a.ts", " - 123"));
  }

  @Test
  public void epochDatesAreNotRealDates() {
    assertFalse(Names.isRealDate(0));
    assertFalse(Names.isRealDate(6 * 3600 * 1000L));
    assertTrue(Names.isRealDate(-219776400000L));
    assertTrue(Names.isRealDate(1798740000000L));
    assertFalse("year 0001 from an XMLTV import", Names.isRealDate(-62135596800000L));
    assertEquals("", Names.plausibleYear("0001"));
    assertEquals("", Names.plausibleYear(""));
    assertEquals("1990", Names.plausibleYear(" 1990 "));
  }

  @Test
  public void datedNamesUseLocalDate() {
    TimeZone tz = TimeZone.getDefault();
    try {
      TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
      long jan2 = 24L * 3600 * 1000 + 3600 * 1000; // 1970-01-02 01:00 UTC
      assertEquals("News - 1970-01-02 - Late Edition.ts", Names.datedEpisodeFileName("News", jan2, "Late Edition", ".ts"));
      assertEquals("Season 1970", Names.seasonFolderNameForDate(jan2));
    } finally {
      TimeZone.setDefault(tz);
    }
  }

  @Test
  public void findsExistingShowFolderDespiteYearAndIdTags() throws Exception {
    File root = Files.createTempDirectory("librarian-names").toFile();
    try {
      File office = new File(root, "The Office (US) (2005)");
      File rock = new File(root, "30 Rock {tvdb-79488}");
      File other = new File(root, "Parks and Recreation (2009)");
      assertTrue(office.mkdir() && rock.mkdir() && other.mkdir());
      assertEquals(office, Names.findExistingFolder(root, "The Office (US)"));
      assertEquals(rock, Names.findExistingFolder(root, "30 Rock"));
      assertEquals(other, Names.findExistingFolder(root, "Parks & Recreation"));
      assertNull(Names.findExistingFolder(root, "Lost"));
    } finally {
      for (File f : root.listFiles()) f.delete();
      root.delete();
    }
  }
}
