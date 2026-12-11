package net.enthusia.autoclicker.forge;

import com.mojang.blaze3d.platform.InputConstants;
import java.nio.file.Path;
import net.enthusia.autoclicker.AutoclickerConfig;
import net.enthusia.autoclicker.client.AutoclickerRuntime;
import net.enthusia.autoclicker.client.ClientFeaturePolicy;
import net.minecraft.SharedConstants;
import net.minecraft.network.Connection;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.ModContainer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.network.Channel;
import net.minecraftforge.network.ChannelBuilder;

@Mod(EnthusiaAutoClickerForge.MOD_ID)
public final class EnthusiaAutoClickerForge {
    public static final String MOD_ID = "enthusia_autoclicker";
    private static final Identifier HANDSHAKE_CHANNEL = Identifier.fromNamespaceAndPath(MOD_ID, "handshake");
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
        Identifier.fromNamespaceAndPath(MOD_ID, "main")
    );
    private static final KeyMapping TOGGLE_KEY = new KeyMapping(
        "key.enthusia_autoclicker.toggle",
        InputConstants.Type.KEYBOARD,
        InputConstants.UNKNOWN.getValue(),
        CATEGORY
    );
    private static final KeyMapping SETTINGS_KEY = new KeyMapping(
        "key.enthusia_autoclicker.settings",
        InputConstants.Type.KEYBOARD,
        InputConstants.KEY_O,
        CATEGORY
    );
    private final AutoclickerRuntime runtime;
    private boolean keysLoaded;
    private Connection activeConnection;
    private static Connection policyConnection;
    private final String modVersion;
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
                    context.enqueueWork(() -> {
                        policyConnection = context.getConnection();
                        ClientFeaturePolicy.apply(payload);
                    });
                })
            .build();

    public EnthusiaAutoClickerForge(FMLJavaModLoadingContext context) {
        ModContainer container = context.getContainer();
        modVersion = container.getModInfo().getVersion().toString();
        Path configPath = FMLPaths.CONFIGDIR.get().resolve("enthusia-autoclicker.properties");
        AutoclickerConfig config = AutoclickerConfig.load(configPath);
        runtime = new AutoclickerRuntime(config, TOGGLE_KEY, SETTINGS_KEY);
        container.registerExtensionPoint(
            ConfigScreenHandler.ConfigScreenFactory.class,
            () -> new ConfigScreenHandler.ConfigScreenFactory(
                parent -> new net.enthusia.autoclicker.client.AutoclickerSettingsScreen(config, parent)
            )
        );
        RegisterKeyMappingsEvent.BUS.addListener(this::registerKeyMappings);
        TickEvent.ClientTickEvent.Pre.BUS.addListener(ignored -> onClientPreTick());
        TickEvent.ClientTickEvent.Post.BUS.addListener(ignored -> onClientTick());

    }

    private void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(TOGGLE_KEY);
        event.register(SETTINGS_KEY);
    }

    private void onClientPreTick() {
        runtime.preTick(Minecraft.getInstance());
    }

    private void onClientTick() {
        Minecraft client = Minecraft.getInstance();
        if (!keysLoaded) {
            keysLoaded = true;
            // Forge registers mod mappings after the initial options read.
            client.options.load(true);
            KeyMapping.resetMapping();
        }
        Connection connection = client.player == null || client.level == null || client.getConnection() == null
            ? null : client.getConnection().getConnection();
        if (connection != activeConnection) {
            activeConnection = connection;
            if (connection != policyConnection || connection == null) {
                ClientFeaturePolicy.reset();
                policyConnection = null;
            }
            if (connection != null) {
                sendHandshake(connection);
            } else {
                runtime.stop(client);
            }
        }
        runtime.tick(client);
    }

    private void sendHandshake(Connection connection) {
        HANDSHAKE_NETWORK.send(new HandshakePayload(
            1,
            modVersion,
            "forge",
            SharedConstants.getCurrentVersion().name()
        ), connection);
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
