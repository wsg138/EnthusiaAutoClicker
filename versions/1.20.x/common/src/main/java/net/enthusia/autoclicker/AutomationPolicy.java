package net.enthusia.autoclicker;

/** Immutable, connection-scoped preferences advertised by a cooperating server.
 *  Protocol 1 legacy flags 0/1 still work. Bit 7 signals extended flags.
 */
public record AutomationPolicy(boolean armorStandAllowed, boolean foodAllowed,
                               boolean armorStandEatingAllowed, PauseMode focus, PauseMode menus) {
    public enum PauseMode {
        PLAYER_CHOICE, REQUIRED, DISABLED;
        public boolean effective(boolean preferred) {
            return this == PLAYER_CHOICE ? preferred : this == REQUIRED;
        }
        public static PauseMode decode(int value) {
            return value == 1 ? REQUIRED : value == 2 ? DISABLED : PLAYER_CHOICE;
        }
    }
    public static final AutomationPolicy FREE =
        new AutomationPolicy(true, true, true, PauseMode.PLAYER_CHOICE, PauseMode.PLAYER_CHOICE);
    public static AutomationPolicy decode(int protocol, int flags, AutomationPolicy current) {
        if (protocol != 1) return current;
        boolean armor = (flags & 1) != 0;
        if ((flags & 128) == 0) {
            return new AutomationPolicy(armor, true, true, PauseMode.PLAYER_CHOICE, PauseMode.PLAYER_CHOICE);
        }
        return new AutomationPolicy(armor, (flags & 2) != 0, (flags & 4) != 0,
            PauseMode.decode((flags >> 3) & 3), PauseMode.decode((flags >> 5) & 3));
    }
}
