package net.enthusia.autoclicker.server;

import org.bukkit.command.PluginCommand;
import org.bukkit.entity.EntityType;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

import java.time.Duration;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import net.enthusia.autoclicker.server.api.EnthusiaAutoClickerClientApi;

public final class EnthusiaServerAutoClickerPlugin extends JavaPlugin {
    private static final long MINIMUM_EVIDENCE_RETENTION_MINUTES = 1L;
    private static final long MAXIMUM_EVIDENCE_RETENTION_MINUTES = 1440L;
    private static final int MINIMUM_EVIDENCE_RECORDS = 100;
    private static final int MAXIMUM_EVIDENCE_RECORDS = 100_000;

    private CombatXHook combatX;
    private AutoClickService service;
    private ClientHandshakeService handshakeService;
    private double maxMovementBlocks;
    private double attackRangeBlocks;
    private double raySizeBlocks;
    private int minimumFixedIntervalTicks;
    private int internalCombatDurationTicks;
    private boolean requireCombatX;
    private boolean requireLineOfSight;
    private boolean preventAttackingThroughBlocks;
    private boolean allowThroughPassableBlocks;
    private boolean stopWhenInventoryOpen;
    private boolean swingWhenNoTarget;
    private boolean stopWhenNoTarget;
    private boolean stopOnTeleport;
    private TargetFilterMode targetFilterMode;
    private Set<EntityType> allowedTargetTypes;
    private Set<EntityType> deniedTargetTypes;
    private boolean denyTamedAnimals;
    private boolean denyPassiveAnimals;
    private boolean allowArmorStandHitting;
    private boolean allowAutomaticEating;
    private boolean allowArmorStandEating;
    private ServerFeaturePolicy.PauseMode focusPausePolicy;
    private ServerFeaturePolicy.PauseMode menuPausePolicy;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        reloadSettings();

        combatX = new CombatXHook();
        combatX.initialize(this);
        getServer().getPluginManager().registerEvents(combatX, this);

        InternalCombatTracker internalCombatTracker = new InternalCombatTracker(this);
        service = new AutoClickService(this, combatX, internalCombatTracker);
        handshakeService = new ClientHandshakeService();
        getServer().getMessenger().registerOutgoingPluginChannel(this, ServerFeaturePolicy.CHANNEL);
        applyClientEvidencePolicy();
        getServer().getMessenger().registerIncomingPluginChannel(
            this,
            ClientHandshakeService.CHANNEL,
            handshakeService
        );
        getServer().getServicesManager().register(
            EnthusiaAutoClickerClientApi.class,
            handshakeService,
            this,
            ServicePriority.Normal
        );
        AutoClickCommand commandExecutor = new AutoClickCommand(this, service, handshakeService);
        PluginCommand command = getCommand("autoclick");
        if (command != null) {
            command.setExecutor(commandExecutor);
            command.setTabCompleter(commandExecutor);
        }

        getServer().getPluginManager().registerEvents(new AutoClickListener(this, service, handshakeService), this);
        getServer().getPluginManager().registerEvents(internalCombatTracker, this);
        getServer().getScheduler().runTaskTimer(this, service::tick, 1L, 1L);
    }

    @Override
    public void onDisable() {
        if (service != null) {
            service.disableAll("plugin disabled");
        }
        getServer().getServicesManager().unregisterAll(this);
        getServer().getMessenger().unregisterIncomingPluginChannel(this);
        getServer().getMessenger().unregisterOutgoingPluginChannel(this);
        if (handshakeService != null) {
            handshakeService.clear();
        }
    }

    private void reloadSettings() {
        maxMovementBlocks = Math.max(0.0D, getConfig().getDouble("max-movement-blocks", 0.75D));
        attackRangeBlocks = Math.max(0.1D, getConfig().getDouble("attack-range-blocks", 3.0D));
        raySizeBlocks = Math.max(0.35D, getConfig().getDouble("ray-size-blocks", 0.35D));
        minimumFixedIntervalTicks = Math.max(1, getConfig().getInt("minimum-fixed-interval-ticks", 1));
        internalCombatDurationTicks = Math.max(1, getConfig().getInt("internal-combat-duration-ticks", 200));
        requireCombatX = getConfig().getBoolean("require-combatx", false);
        requireLineOfSight = getConfig().getBoolean("require-line-of-sight", false);
        preventAttackingThroughBlocks = getConfig().getBoolean("prevent-attacking-through-blocks", true);
        allowThroughPassableBlocks = getConfig().getBoolean("allow-through-passable-blocks", true);
        stopWhenInventoryOpen = getConfig().getBoolean("stop-when-inventory-open", true);
        swingWhenNoTarget = getConfig().getBoolean("swing-when-no-target", true);
        stopWhenNoTarget = getConfig().getBoolean("stop-when-no-target", false);
        stopOnTeleport = getConfig().getBoolean("stop-on-teleport", true);
        targetFilterMode = TargetFilterMode.from(getConfig().getString("target-filter.mode", "DENYLIST"));
        allowedTargetTypes = parseEntityTypes("target-filter.allowed-types");
        deniedTargetTypes = parseEntityTypes("target-filter.denied-types");
        denyTamedAnimals = getConfig().getBoolean("target-filter.deny-tamed-animals", false);
        denyPassiveAnimals = getConfig().getBoolean("target-filter.deny-passive-animals", false);
        allowArmorStandHitting = getConfig().getBoolean("allow-armor-stand-hitting", true);
        allowAutomaticEating = getConfig().getBoolean("client-policy.allow-automatic-eating", true);
        allowArmorStandEating = getConfig().getBoolean("client-policy.allow-armor-stand-eating", true);
        focusPausePolicy = readPauseMode("client-policy.pause-on-focus-loss");
        menuPausePolicy = readPauseMode("client-policy.pause-in-menus");
    }

    private ServerFeaturePolicy.PauseMode readPauseMode(String path) {
        try {
            return ServerFeaturePolicy.PauseMode.parse(getConfig().getString(path, "player-choice"));
        } catch (IllegalArgumentException ex) {
            getLogger().warning("Invalid " + path + "; using required for safety.");
            return ServerFeaturePolicy.PauseMode.REQUIRED;
        }
    }

    void reloadSettingsForCommand() {
        reloadConfig();
        reloadSettings();
        applyClientEvidencePolicy();
        getServer().getOnlinePlayers().forEach(this::sendFeaturePolicy);
        if (combatX != null) {
            combatX.resetAvailabilityWarning();
            combatX.refresh();
        }
    }

    boolean allowArmorStandHitting() {
        return allowArmorStandHitting;
    }

    void sendFeaturePolicy(org.bukkit.entity.Player player) {
        if (player.isOnline() && player.getListeningPluginChannels().contains(ServerFeaturePolicy.CHANNEL)) {
            player.sendPluginMessage(this, ServerFeaturePolicy.CHANNEL,
                ServerFeaturePolicy.encode(allowArmorStandHitting, allowAutomaticEating, allowArmorStandEating,
                    focusPausePolicy, menuPausePolicy));
        }
    }

    private void applyClientEvidencePolicy() {
        if (handshakeService == null) {
            return;
        }
        long configuredRetention = getConfig().getLong(
                "client-evidence.retention-minutes",
                30L
        );
        long retentionMinutes = Math.max(
                MINIMUM_EVIDENCE_RETENTION_MINUTES,
                Math.min(MAXIMUM_EVIDENCE_RETENTION_MINUTES, configuredRetention)
        );
        int configuredMaximum = getConfig().getInt("client-evidence.maximum-records", 2048);
        int maximumRecords = Math.max(
                MINIMUM_EVIDENCE_RECORDS,
                Math.min(MAXIMUM_EVIDENCE_RECORDS, configuredMaximum)
        );
        handshakeService.updatePolicy(Duration.ofMinutes(retentionMinutes), maximumRecords);
    }

    private Set<EntityType> parseEntityTypes(String path) {
        Set<EntityType> types = EnumSet.noneOf(EntityType.class);
        for (String configured : getConfig().getStringList(path)) {
            try {
                types.add(EntityType.valueOf(configured.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException exception) {
                getLogger().warning("Ignoring unknown entity type in " + path + ": " + configured);
            }
        }
        return types;
    }

    double maxMovementBlocks() {
        return maxMovementBlocks;
    }

    double attackRangeBlocks() {
        return attackRangeBlocks;
    }

    double raySizeBlocks() {
        return raySizeBlocks;
    }

    int minimumFixedIntervalTicks() {
        return minimumFixedIntervalTicks;
    }

    int internalCombatDurationTicks() {
        return internalCombatDurationTicks;
    }

    boolean requireCombatX() {
        return requireCombatX;
    }

    boolean requireLineOfSight() {
        return requireLineOfSight;
    }

    boolean preventAttackingThroughBlocks() {
        return preventAttackingThroughBlocks;
    }

    boolean allowThroughPassableBlocks() {
        return allowThroughPassableBlocks;
    }

    boolean stopWhenInventoryOpen() {
        return stopWhenInventoryOpen;
    }

    boolean swingWhenNoTarget() {
        return swingWhenNoTarget;
    }

    boolean stopWhenNoTarget() {
        return stopWhenNoTarget;
    }

    boolean stopOnTeleport() {
        return stopOnTeleport;
    }

    TargetFilterMode targetFilterMode() {
        return targetFilterMode;
    }

    Set<EntityType> allowedTargetTypes() {
        return allowedTargetTypes;
    }

    Set<EntityType> deniedTargetTypes() {
        return deniedTargetTypes;
    }

    boolean denyTamedAnimals() {
        return denyTamedAnimals;
    }

    boolean denyPassiveAnimals() {
        return denyPassiveAnimals;
    }

    enum TargetFilterMode {
        ALLOWLIST,
        DENYLIST;

        static TargetFilterMode from(String value) {
            if (value != null && value.equalsIgnoreCase("ALLOWLIST")) {
                return ALLOWLIST;
            }
            return DENYLIST;
        }
    }
}
