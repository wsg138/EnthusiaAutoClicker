package net.enthusia.autoclicker.server;

/** Version 1: protocol byte, then feature flags (bit 0 = armor stand attack allowed). */
final class ServerFeaturePolicy {
    static final String CHANNEL = "enthusia_autoclicker:policy";
    private ServerFeaturePolicy() {}
    static byte[] encode(boolean armorStandAllowed) {
        return new byte[] {1, (byte) (armorStandAllowed ? 1 : 0)};
    }
}
