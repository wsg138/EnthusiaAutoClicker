package net.enthusia.autoclicker.server;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.ChatColor;
import org.bukkit.FluidCollisionMode;
import org.bukkit.World;
import org.bukkit.entity.Ambient;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Golem;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.entity.WaterMob;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

final class AutoClickService {
    private final EnthusiaServerAutoClickerPlugin plugin;
    private final CombatXHook combatX;
    private final InternalCombatTracker internalCombatTracker;
    private final Map<UUID, AutoClickSession> sessions = new HashMap<>(); // NOPMD - Main-thread session state.
    private final Set<UUID> attackingPlayers = new HashSet<>();

    AutoClickService(
        EnthusiaServerAutoClickerPlugin plugin,
        CombatXHook combatX,
        InternalCombatTracker internalCombatTracker
    ) {
        this.plugin = plugin;
        this.combatX = combatX;
        this.internalCombatTracker = internalCombatTracker;
    }

    void enableCooldown(Player player) {
        sessions.put(player.getUniqueId(), new AutoClickSession(
            player.getUniqueId(),
            player.getLocation(),
            AutoClickMode.COOLDOWN,
            0
        ));
        player.sendMessage(message(ChatColor.GREEN, "enabled", "cooldown mode"));
    }

    void enableFixed(Player player, int intervalTicks) {
        sessions.put(player.getUniqueId(), new AutoClickSession(
            player.getUniqueId(),
            player.getLocation(),
            AutoClickMode.FIXED_INTERVAL,
            intervalTicks
        ));
        player.sendMessage(message(ChatColor.GREEN, "enabled", "every " + intervalTicks + " ticks"));
    }

    void disable(Player player, String reason) {
        AutoClickSession removed = sessions.remove(player.getUniqueId());
        if (removed != null && reason != null && !reason.isBlank()) {
            player.sendMessage(message(ChatColor.RED, "stopped", reason));
        }
    }

    boolean isEnabled(Player player) {
        return sessions.containsKey(player.getUniqueId());
    }

    boolean isAutoAttacking(Player player) {
        return attackingPlayers.contains(player.getUniqueId());
    }

    String status(Player player) {
        AutoClickSession session = sessions.get(player.getUniqueId());
        if (session == null) {
            return message(ChatColor.RED, "off", "");
        }
        if (session.mode() == AutoClickMode.COOLDOWN) {
            return message(ChatColor.GREEN, "on", "cooldown mode");
        }
        return message(ChatColor.GREEN, "on", "every " + session.intervalTicks() + " ticks");
    }

    void tick() {
        internalCombatTracker.cleanupExpired();
        for (UUID playerId : Set.copyOf(sessions.keySet())) {
            Player player = plugin.getServer().getPlayer(playerId);
            AutoClickSession session = sessions.get(playerId);
            if (player == null || session == null) {
                sessions.remove(playerId);
                continue;
            }
            try {
                tick(player, session);
            } catch (RuntimeException exception) {
                sessions.remove(playerId);
                plugin.getLogger().log(java.util.logging.Level.SEVERE,
                    "Disabled autoclicking for " + player.getName() + " after a session tick failure.",
                    exception
                );
                player.sendMessage(message(ChatColor.RED, "stopped", "internal error"));
            }
        }
    }

    private void tick(Player player, AutoClickSession session) {
        if (stopForInvalidState(player, session)) {
            return;
        }
        if (!isAttackReady(player, session)) {
            return;
        }
        attackTargetOrHandleMiss(player);
    }

    private boolean stopForInvalidState(Player player, AutoClickSession session) {
        if (stopForCombatState(player)) {
            return true;
        }
        if (!canUse(player)) {
            disable(player, "you cannot attack right now");
            return true;
        }
        if (plugin.stopWhenInventoryOpen() && hasBlockingInventoryOpen(player)) {
            disable(player, "inventory or menu opened");
            return true;
        }
        if (movedTooFar(player, session)) {
            disable(player, "you moved too far");
            return true;
        }
        return false;
    }

    private boolean stopForCombatState(Player player) {
        if (plugin.requireCombatX() && !combatX.isAvailable()) {
            disable(player, "CombatX is unavailable");
            return true;
        }
        if (combatX.isInCombat(player) || internalCombatTracker.isInCombat(player)) {
            disable(player, "you are in combat");
            return true;
        }
        return false;
    }

    private boolean isAttackReady(Player player, AutoClickSession session) {
        return session.mode() == AutoClickMode.COOLDOWN
            ? player.getAttackCooldown() >= 1.0F
            : session.consumeFixedIntervalTick();
    }

    private void attackTargetOrHandleMiss(Player player) {
        LivingEntity target = findTarget(player);
        if (target != null) {
            attack(player, target);
            return;
        }
        if (plugin.stopWhenNoTarget()) {
            disable(player, "no valid target");
        } else if (plugin.swingWhenNoTarget()) {
            player.swingMainHand();
        }
    }

    private boolean canUse(Player player) {
        return player.isOnline()
            && !player.isDead()
            && player.isValid()
            && player.getGameMode() != GameMode.SPECTATOR
            && player.getGameMode() != GameMode.CREATIVE;
    }

    private boolean hasBlockingInventoryOpen(Player player) {
        InventoryType type = player.getOpenInventory().getType();
        return type != InventoryType.CRAFTING;
    }

    private boolean movedTooFar(Player player, AutoClickSession session) {
        Location anchor = session.anchor();
        Location current = player.getLocation();
        if (!sameWorld(anchor.getWorld(), current.getWorld())) {
            return true;
        }
        double max = plugin.maxMovementBlocks();
        double dx = current.getX() - anchor.getX();
        double dz = current.getZ() - anchor.getZ();
        double dy = Math.max(0.0D, Math.abs(current.getY() - anchor.getY()) - 0.5D);
        return dx * dx + dy * dy + dz * dz > max * max;
    }

    private boolean sameWorld(World first, World second) {
        return first != null && second != null && first.getUID().equals(second.getUID());
    }

    private LivingEntity findTarget(Player player) {
        Location eye = player.getEyeLocation();
        Vector direction = eye.getDirection();
        RayTraceResult result = player.getWorld().rayTraceEntities(
            eye,
            direction,
            plugin.attackRangeBlocks(),
            plugin.raySizeBlocks(),
            entity -> isValidTarget(player, entity)
        );
        if (result == null || !(result.getHitEntity() instanceof LivingEntity livingEntity)) {
            return null;
        }
        if (plugin.preventAttackingThroughBlocks() && isBlockedByTerrain(player, eye, direction, result)) {
            return null;
        }
        return livingEntity;
    }

    private boolean isBlockedByTerrain(Player player, Location eye, Vector direction, RayTraceResult entityHit) {
        Vector hitPosition = entityHit.getHitPosition();
        if (hitPosition == null) {
            return true;
        }
        double targetDistance = hitPosition.distance(eye.toVector());
        if (targetDistance <= 0.0D) {
            return false;
        }
        RayTraceResult blockHit = player.getWorld().rayTraceBlocks(
            eye,
            direction,
            targetDistance,
            FluidCollisionMode.NEVER,
            plugin.allowThroughPassableBlocks()
        );
        return blockHit != null && blockHit.getHitBlock() != null;
    }

    private boolean isValidTarget(Player player, Entity entity) {
        if (!(entity instanceof LivingEntity livingEntity) || entity instanceof Player) {
            return false;
        }
        return !entity.getUniqueId().equals(player.getUniqueId())
            && entity.isValid()
            && !livingEntity.isDead()
            && targetFilterAllows(livingEntity)
            && (!plugin.requireLineOfSight() || player.hasLineOfSight(entity));
    }

    private boolean targetFilterAllows(LivingEntity entity) {
        if (entity.getType() == org.bukkit.entity.EntityType.ARMOR_STAND && !plugin.allowArmorStandHitting()) {
            return false;
        }
        if (plugin.allowedTargetTypes().contains(entity.getType())) {
            return true;
        }
        if (plugin.targetFilterMode() == EnthusiaServerAutoClickerPlugin.TargetFilterMode.ALLOWLIST) {
            return false;
        }
        if (plugin.deniedTargetTypes().contains(entity.getType())) {
            return false;
        }
        if (plugin.denyTamedAnimals() && entity instanceof Tameable tameable && tameable.isTamed()) {
            return false;
        }
        return !isDeniedPassiveMob(entity);
    }

    private boolean isDeniedPassiveMob(LivingEntity entity) {
        return plugin.denyPassiveAnimals() && isPassiveMob(entity);
    }

    private boolean isPassiveMob(LivingEntity entity) {
        return entity instanceof Animals
            || entity instanceof WaterMob
            || entity instanceof Ambient
            || entity instanceof Golem;
    }

    private void attack(Player player, LivingEntity target) {
        attackingPlayers.add(player.getUniqueId());
        try {
            player.swingMainHand();
            // Keep real attacks on the normal server path. Bukkit/Paper applies cooldown-scaled
            // damage, durability, enchantments, sweeping, and cancellation through this call.
            player.attack(target);
        } finally {
            attackingPlayers.remove(player.getUniqueId());
        }
    }

    void disableAll(String reason) {
        for (UUID playerId : Set.copyOf(sessions.keySet())) {
            Player player = plugin.getServer().getPlayer(playerId);
            if (player != null) {
                disable(player, reason);
            } else {
                sessions.remove(playerId);
            }
        }
    }

    private String message(ChatColor statusColor, String status, String detail) {
        String base = ChatColor.GOLD + "AutoClicker " + statusColor + status;
        if (detail == null || detail.isBlank()) {
            return base + ChatColor.GOLD + ".";
        }
        return base + ChatColor.GRAY + ": " + ChatColor.WHITE + detail + ChatColor.GRAY + ".";
    }
}
