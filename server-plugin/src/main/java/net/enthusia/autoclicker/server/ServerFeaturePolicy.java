package net.enthusia.autoclicker.server;

import java.util.Locale;

/** Protocol 1 remains two bytes. Bit 7 marks the extended flags; bit 0 is unchanged. */
final class ServerFeaturePolicy {
    static final String CHANNEL = "enthusia_autoclicker:policy";
    enum PauseMode {
        PLAYER_CHOICE, REQUIRED, DISABLED;
        static PauseMode parse(String value) {
            if (value == null) return PLAYER_CHOICE;
            return valueOf(value.trim().toUpperCase(Locale.ROOT).replace('-', '_'));
        }
    }
    private ServerFeaturePolicy() {}
    static byte[] encode(boolean armorStandAllowed, boolean foodAllowed, boolean armorStandEatingAllowed,
                         PauseMode focus, PauseMode menus) {
        int flags = 128 | (armorStandAllowed ? 1 : 0) | (foodAllowed ? 2 : 0)
            | (armorStandEatingAllowed ? 4 : 0) | (focus.ordinal() << 3) | (menus.ordinal() << 5);
        return new byte[] {1, (byte) flags};
    }
}
