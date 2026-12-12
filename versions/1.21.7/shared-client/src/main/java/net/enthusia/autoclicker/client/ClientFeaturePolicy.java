package net.enthusia.autoclicker.client;

import net.enthusia.autoclicker.AutomationPolicy;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Current connection's server-advertised restrictions; never persisted across servers. */
public final class ClientFeaturePolicy {
    private static volatile AutomationPolicy state = AutomationPolicy.FREE;
    private ClientFeaturePolicy() {}
    public static void reset() { state = AutomationPolicy.FREE; }
    public static void apply(int protocol, int flags) { state = AutomationPolicy.decode(protocol, flags, state); }
    public static void apply(PolicyPayload payload) { apply(payload.protocol(), payload.flags()); }
    public static boolean armorStandAllowed() { return state.armorStandAllowed(); }
    public static boolean foodAllowed() { return state.foodAllowed(); }
    public static boolean armorStandEatingAllowed() { return state.foodAllowed() && state.armorStandEatingAllowed(); }
    public static boolean pauseOnFocusLoss(boolean preferred) { return state.focus().effective(preferred); }
    public static boolean pauseInMenus(boolean preferred) { return state.menus().effective(preferred); }
    public static boolean focusLocked() { return state.focus() != AutomationPolicy.PauseMode.PLAYER_CHOICE; }
    public static boolean menusLocked() { return state.menus() != AutomationPolicy.PauseMode.PLAYER_CHOICE; }
    public record PolicyPayload(int protocol, int flags) implements CustomPacketPayload {
        public static final ResourceLocation CHANNEL = ResourceLocation.fromNamespaceAndPath("enthusia_autoclicker", "policy");
        public static final Type<PolicyPayload> TYPE = new Type<>(CHANNEL);
        public static final StreamCodec<RegistryFriendlyByteBuf, PolicyPayload> CODEC = CustomPacketPayload.codec(
            (payload, buffer) -> { buffer.writeByte(payload.protocol()); buffer.writeByte(payload.flags()); },
            buffer -> new PolicyPayload(buffer.readUnsignedByte(), buffer.readUnsignedByte()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
}
