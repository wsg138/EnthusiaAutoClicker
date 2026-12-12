package net.enthusia.autoclicker;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
class FocusPauseConfigTest {
 @TempDir Path dir;
 @Test void legacySettingsAndOptInRoundTrip() throws Exception {
  Path p=dir.resolve("config.properties");
  Files.writeString(p,"config-version=3\nleft-interval-ms=2000\nright-enabled=true\n");
  var c=AutoclickerConfig.load(p);
  assertFalse(c.pauseOnFocusLoss()); assertEquals(2000,c.leftIntervalMillis()); assertTrue(c.rightEnabled());
  c.setPauseOnFocusLoss(true);c.save();
  var updated=AutoclickerConfig.load(p);
  assertTrue(updated.pauseOnFocusLoss());assertEquals(2000,updated.leftIntervalMillis());assertTrue(updated.rightEnabled());
 }
}
