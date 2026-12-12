package net.enthusia.autoclicker.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.enthusia.autoclicker.AutoclickerConfig;
import net.enthusia.autoclicker.AutoclickerEngine;
import net.enthusia.autoclicker.DurationParser;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import org.lwjgl.sdl.SDLKeyboard;
import org.lwjgl.sdl.SDLMouse;

public final class AutoclickerRuntime {
    private final AutoclickerConfig config;
    private final AutoclickerEngine engine = new AutoclickerEngine();
    private final AutoclickerExtrasRuntime extras;
    private final KeyMapping toggleKey;
    private final KeyMapping settingsKey;
    private boolean leftApplied;
    private boolean leftQueued;
    private boolean rightQueued;
    private boolean armorStandBlocked;
    private boolean rightApplied;
    private boolean foodApplied;
    private long nextFoodAttemptMillis;
    private long continuousUseStartedMillis;

    public AutoclickerRuntime(
        AutoclickerConfig config,
        KeyMapping toggleKey,
        KeyMapping settingsKey
    ) {
        this.config = config;
        this.extras = new AutoclickerExtrasRuntime(config);
        this.toggleKey = toggleKey;
        this.settingsKey = settingsKey;
    }

    public void tick(Minecraft client) {
        releaseAppliedKeys(client);

        while (toggleKey.consumeClick()) {
            engine.toggle(config, now());
            showStatus(client, engine.isEnabled() ? "Enabled" : "Disabled");
        }

        while (settingsKey.consumeClick()) {
            if (client.gui.screen() == null) {
                client.gui.setScreen(new AutoclickerSettingsScreen(config, null)); // NOPMD - fresh screen per key-open event
            }
        }

        long nowMillis = now();
        if (engine.updateTimer(nowMillis)) {
            showStatus(client, "Timed run complete");
            return;
        }

        boolean inWorld = client.player != null
            && client.level != null
            && client.gameMode != null;
        if (!inWorld && engine.isEnabled()) {
            engine.setEnabled(false, config, nowMillis);
            continuousUseStartedMillis = 0L;
            return;
        }

        boolean menuOpen = client.gui.screen() != null;
        boolean safe = inWorld && (!menuOpen || !ClientFeaturePolicy.pauseInMenus(config.pauseInMenus()))
            && (!ClientFeaturePolicy.pauseOnFocusLoss(config.pauseOnFocusLoss()) || client.getWindow().isFocused());
        updateContinuousUseTimer(safe, nowMillis);
        if (safe && !menuOpen && engine.isEnabled()) {
            AutoclickerExtrasRuntime.TickResult extrasResult = extras.tick(client, nowMillis);
            if (extrasResult.stopReason() != null) {
                engine.setEnabled(false, config, nowMillis);
                showStatus(client, extrasResult.stopReason());
            }
            if (extrasResult.pauseTick()) {
                return;
            }
        }
        boolean usingItem = client.player != null && client.player.isUsingItem();
        boolean foodActive = safe && !menuOpen && shouldEatOffhand(client, nowMillis);
        boolean playerTargeted = safe && isTargetingPlayer(client);
        AutoclickerEngine.TickDecision decision = engine.decide(
            config,
            nowMillis,
            safe,
            usingItem,
            foodActive,
            playerTargeted
        );

        // Vanilla suppresses keybind handling in most screens. Never queue clicks into a GUI.
        if (menuOpen) return;
        if (decision.holdFood()) {
            startOrContinueEating(client);
            foodApplied = rightApplied;
        } else if (decision.clickRight()) {
            KeyMapping.click(boundKey(client.options.keyUse));
            rightQueued = true;
        }
        boolean blocked = safe && engine.isEnabled() && !ClientFeaturePolicy.armorStandAllowed()
            && isTargetingArmorStand(client);
        if (blocked && !armorStandBlocked) {
            showStatus(client, "Paused left click: server disables armor stand attacks");
        }
        armorStandBlocked = blocked;
        if (decision.clickLeft() && !blocked && !client.options.keyAttack.isUnbound()) {
            KeyMapping.click(boundKey(client.options.keyAttack));
            leftQueued = true;
        }
        if (decision.holdRight()) {
            client.options.keyUse.setDown(true);
            rightApplied = true;
        }
        if (decision.holdLeft() && !blocked) {
            client.options.keyAttack.setDown(true);
            leftApplied = true;
        }
    }

    public void stop(Minecraft client) {
        engine.setEnabled(false, config, now());
        releaseAppliedKeys(client);
    }

    public void preTick(Minecraft client) {
        boolean menuOpen = client.gui.screen() != null;
        boolean foodRevoked = foodApplied && (!ClientFeaturePolicy.foodAllowed()
            || (isTargetingArmorStand(client) && !ClientFeaturePolicy.armorStandEatingAllowed()));
        if (foodRevoked && rightApplied) {
            restorePhysicalState(client, client.options.keyUse);
            rightApplied = false;
        }
        foodApplied = false;
        if (menuOpen || (!ClientFeaturePolicy.armorStandAllowed() && isTargetingArmorStand(client))
            || (ClientFeaturePolicy.pauseOnFocusLoss(config.pauseOnFocusLoss()) && !client.getWindow().isFocused())) {
            if (leftApplied) {
                restorePhysicalState(client, client.options.keyAttack);
                leftApplied = false;
            }
            if (leftQueued) {
                client.options.keyAttack.consumeClick();
            }
        }
        if (menuOpen || (ClientFeaturePolicy.pauseOnFocusLoss(config.pauseOnFocusLoss()) && !client.getWindow().isFocused())) {
            if (rightApplied) {
                restorePhysicalState(client, client.options.keyUse);
                rightApplied = false;
            }
            if (rightQueued) {
                client.options.keyUse.consumeClick();
            }
        }
        leftQueued = false;
        rightQueued = false;
        if (!engine.isEnabled() || !isTargetingPlayer(client)) {
            return;
        }
        if (leftApplied) {
            client.options.keyAttack.setDown(false);
        }
        if (rightApplied) {
            client.options.keyUse.setDown(false);
        }
        while (client.options.keyAttack.consumeClick()) {
            // Remove queued automated input before vanilla handles the player target.
        }
        while (client.options.keyUse.consumeClick()) {
            // Remove queued automated input before vanilla handles the player target.
        }
    }

    private void releaseAppliedKeys(Minecraft client) {
        if (leftApplied) {
            restorePhysicalState(client, client.options.keyAttack);
            leftApplied = false;
        }
        if (rightApplied) {
            restorePhysicalState(client, client.options.keyUse);
            rightApplied = false;
        }
    }

    private static void restorePhysicalState(Minecraft client, KeyMapping mapping) {
        InputConstants.Key key = boundKey(mapping);
        boolean physicallyDown = client.getWindow().isFocused() && !mapping.isUnbound()
            && switch (key.getType()) {
                case MOUSE -> {
                    int button = key.getValue();
                    yield button >= 1 && button <= 8
                        && (SDLMouse.SDL_GetMouseState((java.nio.FloatBuffer) null, null) & (1 << (button - 1))) != 0;
                }
                case KEYBOARD -> {
                    var keyboardState = SDLKeyboard.SDL_GetKeyboardState();
                    int scancode = key.getValue();
                    yield keyboardState != null && scancode >= 0 && scancode < keyboardState.limit()
                        && keyboardState.get(scancode) != 0;
                }
            };
        mapping.setDown(physicallyDown);
    }

    private static InputConstants.Key boundKey(KeyMapping mapping) {
        return InputConstants.getKey(mapping.saveString());
    }

    private static long now() {
        return System.nanoTime() / 1_000_000L;
    }

    private boolean shouldEatOffhand(Minecraft client, long nowMillis) {
        if (!config.leftEnabled() || !config.foodEnabled() || !ClientFeaturePolicy.foodAllowed() || client.player == null) {
            return false;
        }

        ItemStack offhand = client.player.getOffhandItem();
        var food = offhand.get(DataComponents.FOOD);
        boolean offhandFood = food != null && offhand.has(DataComponents.CONSUMABLE);
        if (!offhandFood) {
            return false;
        }

        if (isTargetingArmorStand(client) && !ClientFeaturePolicy.armorStandEatingAllowed()) return false;
        if (client.player.isUsingItem()) {
            return client.player.getUsedItemHand() == InteractionHand.OFF_HAND;
        }
        boolean readyToEat = client.player.getFoodData().getFoodLevel() <= config.foodLevelThreshold()
            && client.player.canEat(food.canAlwaysEat())
            && !client.player.getCooldowns().isOnCooldown(offhand);
        if (!readyToEat) {
            return false;
        }
        long continuousUseMillis = continuousUseStartedMillis == 0L
            ? 0L
            : nowMillis - continuousUseStartedMillis;
        return extras.canEatThroughTarget(client, continuousUseMillis);
    }

    private void startOrContinueEating(Minecraft client) {
        if (client.player == null || client.gameMode == null) {
            return;
        }
        long nowMillis = now();
        if (!client.player.isUsingItem() && nowMillis >= nextFoodAttemptMillis) {
            nextFoodAttemptMillis = nowMillis + DurationParser.MINIMUM_CLICK_INTERVAL_MILLIS;
            client.gameMode.useItem(client.player, InteractionHand.OFF_HAND);
        }
        if (client.player.isUsingItem() && client.player.getUsedItemHand() == InteractionHand.OFF_HAND) {
            client.options.keyUse.setDown(true);
            rightApplied = true;
        }
    }

    private void showStatus(Minecraft client, String status) {
        if (config.statusMessages() && client.player != null) {
            client.player.sendOverlayMessage(
                Component.literal("[Enthusia AutoClicker] ").withStyle(ChatFormatting.AQUA)
                    .append(Component.literal(status).withStyle(ChatFormatting.GRAY))
            );
        }
    }

    private void updateContinuousUseTimer(boolean safe, long nowMillis) {
        if (!engine.isEnabled() || !safe) {
            continuousUseStartedMillis = 0L;
        } else if (continuousUseStartedMillis == 0L) {
            continuousUseStartedMillis = nowMillis;
        }
    }

    private static boolean isTargetingArmorStand(Minecraft client) {
        return client.hitResult instanceof EntityHitResult entityHit
            && entityHit.getEntity() instanceof net.minecraft.world.entity.decoration.ArmorStand;
    }

    private static boolean isTargetingPlayer(Minecraft client) {
        return client.hitResult instanceof EntityHitResult entityHit
            && entityHit.getEntity() instanceof Player;
    }

}
