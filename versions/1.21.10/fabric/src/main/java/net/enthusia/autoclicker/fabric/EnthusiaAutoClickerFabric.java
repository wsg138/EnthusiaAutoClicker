package net.enthusia.autoclicker.fabric;

import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Path;
import net.enthusia.autoclicker.AutoclickerConfig;
import net.enthusia.autoclicker.client.AutoclickerRuntime;
import net.enthusia.autoclicker.client.ClientFeaturePolicy;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

public final class EnthusiaAutoClickerFabric implements ClientModInitializer {
    private static final ResourceLocation HANDSHAKE_CHANNEL = ResourceLocation.fromNamespaceAndPath(
        "enthusia_autoclicker",
        "handshake"
    );
    private static final KeyMapping.Category CATEGORY_KEY = KeyMapping.Category.register(ResourceLocation.fromNamespaceAndPath("enthusia_autoclicker", "main"));

    private static AutoclickerConfig config;

    @Override
    public void onInitializeClient() {
        PayloadTypeRegistry.playS2C().register(ClientFeaturePolicy.PolicyPayload.TYPE, ClientFeaturePolicy.PolicyPayload.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(ClientFeaturePolicy.PolicyPayload.TYPE,
            (payload, context) -> ClientFeaturePolicy.apply(payload));
        ClientPlayConnectionEvents.INIT.register((handler, client) -> ClientFeaturePolicy.reset());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientFeaturePolicy.reset());
        PayloadTypeRegistry.playC2S().register(HandshakePayload.TYPE, HandshakePayload.CODEC);
        KeyMapping toggleKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.enthusia_autoclicker.toggle",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_UNKNOWN,
            CATEGORY_KEY
        ));
        KeyMapping settingsKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
            "key.enthusia_autoclicker.settings",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_O,
            CATEGORY_KEY
        ));

        AutoclickerConfig loadedConfig = getOrLoadConfig();
        AutoclickerRuntime runtime = new AutoclickerRuntime(loadedConfig, toggleKey, settingsKey);
        ClientTickEvents.START_CLIENT_TICK.register(runtime::preTick);
        ClientTickEvents.END_CLIENT_TICK.register(runtime::tick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(runtime::stop);
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> sendHandshake());
    }

    public static Screen createConfigScreen(Screen parent) {
        return new net.enthusia.autoclicker.client.AutoclickerSettingsScreen(getOrLoadConfig(), parent);
    }

    private static AutoclickerConfig getOrLoadConfig() {
        synchronized (EnthusiaAutoClickerFabric.class) {
            if (config == null) {
                Path configPath = FabricLoader.getInstance().getConfigDir().resolve("enthusia-autoclicker.properties");
                config = AutoclickerConfig.load(configPath);
            }
            return config;
        }
    }

    private static void sendHandshake() {
        ClientPlayNetworking.send(new HandshakePayload(
            1,
            FabricLoader.getInstance().getModContainer("enthusia_autoclicker")
                .map(container -> container.getMetadata().getVersion().getFriendlyString())
                .orElse("unknown"),
            "fabric",
            FabricLoader.getInstance().getModContainer("minecraft")
                .map(container -> container.getMetadata().getVersion().getFriendlyString())
                .orElse("unknown")
        ));
    }

    private record HandshakePayload(
        int protocolVersion,
        String modVersion,
        String loader,
        String minecraftVersion
    ) implements CustomPacketPayload {
        private static final CustomPacketPayload.Type<HandshakePayload> TYPE =
            new CustomPacketPayload.Type<>(HANDSHAKE_CHANNEL);
        private static final StreamCodec<RegistryFriendlyByteBuf, HandshakePayload> CODEC =
            CustomPacketPayload.codec(HandshakePayload::write, HandshakePayload::read);

        private static HandshakePayload read(FriendlyByteBuf buffer) {
            return new HandshakePayload(buffer.readByte(), buffer.readUtf(), buffer.readUtf(), buffer.readUtf());
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeByte(protocolVersion);
            buffer.writeUtf(modVersion);
            buffer.writeUtf(loader);
            buffer.writeUtf(minecraftVersion);
        }

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }
}
