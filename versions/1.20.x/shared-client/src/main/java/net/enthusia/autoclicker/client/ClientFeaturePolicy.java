package net.enthusia.autoclicker.client;


/** Current connection's server-advertised restrictions; never persisted across servers. */
public final class ClientFeaturePolicy {
    private enum State { UNKNOWN, ALLOWED, BLOCKED }
    private static volatile State state = State.UNKNOWN;
    private ClientFeaturePolicy() {}
    public static void reset() { state = State.UNKNOWN; }
    public static void apply(int protocol, int flags) {
        if (protocol == 1) {
            state = (flags & 1) != 0 ? State.ALLOWED : State.BLOCKED;
        }
    }
    public static boolean armorStandAllowed() { return state != State.BLOCKED; }
    public static String status() {
        return switch (state) {
            case UNKNOWN -> "Server policy: not advertised (check server rules)";
            case ALLOWED -> "Server policy: armor stand attacks allowed";
            case BLOCKED -> "Server policy: armor stand attacks disabled";
        };
    }
}
