package net.enthusia.autoclicker.forge;

import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Path;
import net.enthusia.autoclicker.AutoclickerConfig;
import net.enthusia.autoclicker.client.AutoclickerRuntime;
import net.enthusia.autoclicker.client.ClientFeaturePolicy;
import net.minecraft.SharedConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.network.Channel;
import net.minecraftforge.network.ChannelBuilder;
import org.lwjgl.glfw.GLFW;

@Mod(EnthusiaAutoClickerForge.MOD_ID)
public final class EnthusiaAutoClickerForge {
    public static final String MOD_ID = "enthusia_autoclicker";
    private static final String CATEGORY_KEY = "key.category.enthusia_autoclicker.main";
    private static final ResourceLocation HANDSHAKE_CHANNEL = ResourceLocation.fromNamespaceAndPath(MOD_ID, "handshake");

    private static final KeyMapping TOGGLE_KEY = new KeyMapping(
        "key.enthusia_autoclicker.toggle",
        InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_UNKNOWN,
        CATEGORY_KEY
    );
    private static final KeyMapping SETTINGS_KEY = new KeyMapping(
        "key.enthusia_autoclicker.settings",
        InputConstants.Type.KEYSYM,
        GLFW.GLFW_KEY_O,
        CATEGORY_KEY
    );
    private final AutoclickerRuntime runtime;
    private static final Channel<CustomPacketPayload> HANDSHAKE_NETWORK = ChannelBuilder.named(HANDSHAKE_CHANNEL)
        .optional()
        .payloadChannel()
        .play()
        .serverbound()
        .add(HandshakePayload.TYPE, HandshakePayload.CODEC, (payload, context) -> {})
        .build();

    private static final Channel<CustomPacketPayload> POLICY_NETWORK =
        ChannelBuilder.named(ClientFeaturePolicy.PolicyPayload.CHANNEL).optional()
            .payloadChannel().play().clientbound()
            .add(ClientFeaturePolicy.PolicyPayload.TYPE, ClientFeaturePolicy.PolicyPayload.CODEC,
                (payload, context) -> {
                    context.setPacketHandled(true);
                    context.enqueueWork(() -> ClientFeaturePolicy.apply(payload));
                })
            .build();

    public EnthusiaAutoClickerForge() {
        Path configPath = FMLPaths.CONFIGDIR.get().resolve("enthusia-autoclicker.properties");
        AutoclickerConfig config = AutoclickerConfig.load(configPath);
        runtime = new AutoclickerRuntime(config, TOGGLE_KEY, SETTINGS_KEY);

        ModLoadingContext.get().registerExtensionPoint(
            ConfigScreenHandler.ConfigScreenFactory.class,
            () -> new ConfigScreenHandler.ConfigScreenFactory(
                (parent) -> new net.enthusia.autoclicker.client.AutoclickerSettingsScreen(config, parent)
            )
        );

        FMLJavaModLoadingContext.get().getModEventBus().addListener(this::onRegisterKeys);
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            runtime.preTick(Minecraft.getInstance());
        } else if (event.phase == TickEvent.Phase.END) {
            runtime.tick(Minecraft.getInstance());
        }
    }

    @SubscribeEvent
    public void onClientLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        ClientFeaturePolicy.reset();
        HANDSHAKE_NETWORK.send(new HandshakePayload(
            1,
            ModList.get().getModContainerById(MOD_ID)
                .map(container -> container.getModInfo().getVersion().toString())
                .orElse("unknown"),
            "forge",
            SharedConstants.getCurrentVersion().getName()
        ), event.getConnection());
    }

    @SubscribeEvent
    public void onClientLogout(ClientPlayerNetworkEvent.LoggingOut event) { ClientFeaturePolicy.reset(); }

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

    public void onRegisterKeys(RegisterKeyMappingsEvent event) {
        event.register(TOGGLE_KEY);
        event.register(SETTINGS_KEY);
    }
}
