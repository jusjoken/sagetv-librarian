package librarian;

import static org.junit.Assert.*;

import java.util.Arrays;
import java.util.TimeZone;
import org.junit.Test;

public class NfoTest {
  @Test
  public void writesEscapedEpisodeAndShowXml() {
    TimeZone tz = TimeZone.getDefault();
    try {
      TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
      Nfo.Info i = new Nfo.Info();
      i.showTitle = "Tom & Jerry";
      i.episodeTitle = "Cat <Fight>";
      i.plot = "A \"plot\"";
      i.season = 2;
      i.episode = 5;
      i.airedMillis = 86400000L * 365; // 1971-01-01
      i.externalId = "EP0001";
      i.tvdbId = "12345";
      i.genres = Arrays.asList("Comedy", "Animated");
      i.actors = Arrays.asList("Tom", "Jerry");
      String ep = Nfo.episode(i);
      assertTrue(ep.startsWith("<?xml"));
      assertTrue(ep.contains("<title>Cat &lt;Fight&gt;</title>"));
      assertTrue(ep.contains("<showtitle>Tom &amp; Jerry</showtitle>"));
      assertTrue(ep.contains("<season>2</season>") && ep.contains("<episode>5</episode>"));
      assertTrue(ep.contains("<aired>1971-01-01</aired>"));
      assertTrue(ep.contains("<plot>A &quot;plot&quot;</plot>"));
      assertTrue(ep.contains("<uniqueid type=\"sagetv\">EP0001</uniqueid>"));
      assertTrue(ep.contains("<name>Jerry</name>"));
      String show = Nfo.tvshow(i);
      assertTrue(show.contains("<uniqueid type=\"tvdb\" default=\"true\">12345</uniqueid>"));
      assertTrue(show.contains("<genre>Animated</genre>"));
      i.episodeTitle = "";
      assertTrue(Nfo.episode(i).contains("<title>1971-01-01</title>"));
      i.movie = true;
      i.year = "1999";
      assertTrue(Nfo.movie(i).contains("<year>1999</year>"));
    } finally {
      TimeZone.setDefault(tz);
    }
  }
}
