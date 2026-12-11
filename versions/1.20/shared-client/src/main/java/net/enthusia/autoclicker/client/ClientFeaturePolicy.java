package net.enthusia.autoclicker.client;

import net.enthusia.autoclicker.AutomationPolicy;


/** Current connection's server-advertised restrictions; never persisted across servers. */
public final class ClientFeaturePolicy {
    private static volatile AutomationPolicy state = AutomationPolicy.FREE;
    private ClientFeaturePolicy() {}
    public static void reset() { state = AutomationPolicy.FREE; }
    public static void apply(int protocol, int flags) { state = AutomationPolicy.decode(protocol, flags, state); }
    public static boolean armorStandAllowed() { return state.armorStandAllowed(); }
    public static boolean foodAllowed() { return state.foodAllowed(); }
    public static boolean armorStandEatingAllowed() { return state.foodAllowed() && state.armorStandEatingAllowed(); }
    public static boolean pauseOnFocusLoss(boolean preferred) { return state.focus().effective(preferred); }
    public static boolean pauseInMenus(boolean preferred) { return state.menus().effective(preferred); }
    public static boolean focusLocked() { return state.focus() != AutomationPolicy.PauseMode.PLAYER_CHOICE; }
    public static boolean menusLocked() { return state.menus() != AutomationPolicy.PauseMode.PLAYER_CHOICE; }
}
