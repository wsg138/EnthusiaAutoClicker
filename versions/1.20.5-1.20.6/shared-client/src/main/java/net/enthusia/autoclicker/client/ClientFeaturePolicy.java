package net.enthusia.autoclicker.client;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Current connection's server-advertised restrictions; never persisted across servers. */
public final class ClientFeaturePolicy {
    private enum State { UNKNOWN, ALLOWED, BLOCKED }
    private static volatile State state = State.UNKNOWN;
    private ClientFeaturePolicy() {}
    public static void reset() { state = State.UNKNOWN; }
    public static void apply(PolicyPayload payload) {
        if (payload.protocol() == 1) {
            state = (payload.flags() & 1) != 0 ? State.ALLOWED : State.BLOCKED;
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
    public record PolicyPayload(int protocol, int flags) implements CustomPacketPayload {
        public static final ResourceLocation CHANNEL = new ResourceLocation("enthusia_autoclicker", "policy");
        public static final Type<PolicyPayload> TYPE = new Type<>(CHANNEL);
        public static final StreamCodec<RegistryFriendlyByteBuf, PolicyPayload> CODEC = CustomPacketPayload.codec(
            (payload, buffer) -> { buffer.writeByte(payload.protocol()); buffer.writeByte(payload.flags()); },
            buffer -> new PolicyPayload(buffer.readUnsignedByte(), buffer.readUnsignedByte()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
}
