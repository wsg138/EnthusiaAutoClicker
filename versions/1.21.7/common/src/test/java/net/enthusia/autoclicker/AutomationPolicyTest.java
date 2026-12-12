package net.enthusia.autoclicker;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Path;
import java.nio.file.Files;
import static org.junit.jupiter.api.Assertions.*;
import static net.enthusia.autoclicker.AutomationPolicy.PauseMode.*;
class AutomationPolicyTest {
    @Test void legacyAndUnknownProtocol() {
        var p = AutomationPolicy.decode(1,0,AutomationPolicy.FREE);
        assertFalse(p.armorStandAllowed()); assertTrue(p.foodAllowed()); assertTrue(p.armorStandEatingAllowed());
        assertEquals(PLAYER_CHOICE,p.focus()); assertEquals(PLAYER_CHOICE,p.menus());
        assertSame(p, AutomationPolicy.decode(99,255,p));
        assertEquals(AutomationPolicy.FREE, AutomationPolicy.decode(1,1,p));
    }
    @Test void extendedFlags() {
        var p = AutomationPolicy.decode(1,200,AutomationPolicy.FREE);
        assertFalse(p.armorStandAllowed()); assertFalse(p.foodAllowed()); assertFalse(p.armorStandEatingAllowed());
        assertEquals(REQUIRED,p.focus()); assertEquals(DISABLED,p.menus());
        assertTrue(p.focus().effective(false)); assertFalse(p.menus().effective(true));
        assertEquals(AutomationPolicy.FREE, AutomationPolicy.decode(1,135,p));
        assertTrue(PLAYER_CHOICE.effective(true)); assertFalse(PLAYER_CHOICE.effective(false));
    }
    @Test void preferencesRemainLocal(@TempDir Path dir) throws Exception {
        Path f=dir.resolve("config.properties");
        Files.writeString(f,"config-version=3\nleft-enabled=true\n");
        var c=AutoclickerConfig.load(f);
        assertFalse(c.pauseOnFocusLoss()); assertTrue(c.pauseInMenus());
        c.setPauseInMenus(false); c.setPauseOnFocusLoss(true); c.save();
        c=AutoclickerConfig.load(f);
        assertFalse(c.pauseInMenus()); assertTrue(c.pauseOnFocusLoss());
    }
}
