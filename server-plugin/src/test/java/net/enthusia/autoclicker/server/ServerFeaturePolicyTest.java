package net.enthusia.autoclicker.server;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static net.enthusia.autoclicker.server.ServerFeaturePolicy.PauseMode.*;
class ServerFeaturePolicyTest {
    @Test void defaultsAndLegacyArmorBit() {
        assertArrayEquals(new byte[]{1,(byte)135}, ServerFeaturePolicy.encode(true,true,true,PLAYER_CHOICE,PLAYER_CHOICE));
        assertArrayEquals(new byte[]{1,(byte)134}, ServerFeaturePolicy.encode(false,true,true,PLAYER_CHOICE,PLAYER_CHOICE));
    }
    @Test void restrictionsAndForcedPauses() {
        assertArrayEquals(new byte[]{1,(byte)200}, ServerFeaturePolicy.encode(false,false,false,REQUIRED,DISABLED));
        assertArrayEquals(new byte[]{1,(byte)176}, ServerFeaturePolicy.encode(false,false,false,DISABLED,REQUIRED));
    }
    @Test void parseModes() {
        assertEquals(PLAYER_CHOICE, ServerFeaturePolicy.PauseMode.parse("player-choice"));
        assertEquals(REQUIRED, ServerFeaturePolicy.PauseMode.parse("required"));
        assertEquals(DISABLED, ServerFeaturePolicy.PauseMode.parse("disabled"));
        assertThrows(IllegalArgumentException.class, () -> ServerFeaturePolicy.PauseMode.parse("typo"));
    }
}
