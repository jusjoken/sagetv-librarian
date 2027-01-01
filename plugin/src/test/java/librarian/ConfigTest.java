package librarian;

import static org.junit.Assert.*;

import org.junit.Test;

public class ConfigTest {
  @Test
  public void helpTextFitsTheSettingsScreen() {
    for (String key : Config.SETTINGS) {
      String help = Config.help(key);
      assertTrue(key + " help is " + help.length() + " chars: " + help, help.length() <= Config.MAX_HELP_LENGTH);
      assertFalse(key + " has no label", Config.label(key).equals(key));
      assertTrue(key + " label too long", Config.label(key).length() <= 36);
    }
  }
}
