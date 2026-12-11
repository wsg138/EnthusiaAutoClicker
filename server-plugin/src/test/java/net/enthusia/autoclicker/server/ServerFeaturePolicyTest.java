package net.enthusia.autoclicker.server;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ServerFeaturePolicyTest {
    @Test void defaultAndRestrictedWireFormat() {
        assertArrayEquals(new byte[]{1,1}, ServerFeaturePolicy.encode(true));
        assertArrayEquals(new byte[]{1,0}, ServerFeaturePolicy.encode(false));
    }
}
