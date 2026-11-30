package com.abyssredemption.abstool.client.boat;

import com.abyssredemption.abstool.client.vault.config.ConfigManager;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.DispenserScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class BoatAssist {
    private static final int DISPENSER_SLOTS = 9;
    private static final int MAX_SCAN_RADIUS = 6;
    private static final int CHECK_COOLDOWN = 60;
    private static final int USE_INTERVAL = 10;
    private static final int MENU_TIMEOUT = 30;
    private static final Map<BlockPos, Long> checked = new HashMap<>();

    private static ClientLevel level;
    private static LocalPlayer player;
    private static long ticks;
    private static long nextScan;
    private static long nextAttack;
    private static Probe pending;

    private static final class Probe {
        final BlockPos position;
        final long expiresAt;
        DispenserMenu menu;
        boolean synchronizedContents;

        Probe(BlockPos position) {
            this.position = position;
            expiresAt = ticks + MENU_TIMEOUT;
        }
    }

    private BoatAssist() {}

    public static void tick(Minecraft client) {
        if (level != client.level || player != client.player) {
            level = client.level;
            player = client.player;
            checked.clear();
            pending = null;
            ticks = nextScan = nextAttack = 0;
        }
        ticks++;
        var config = ConfigManager.get();
        if (pending != null) {
            finishProbe(client, config.autoRefillBoatDispensers);
            return;
        }
        if ((!config.autoBreakBoats && !config.autoRefillBoatDispensers) || !canInteract(client)
                || client.gui.screen() != null || player.containerMenu != player.inventoryMenu
                || client.options.keyUse.isDown() || client.options.keyAttack.isDown() || client.gameMode.isDestroying()) {
            return;
        }
        if (config.autoRefillBoatDispensers && ticks >= nextScan) {
            nextScan = ticks + USE_INTERVAL;
            if (hasBoat() && openDispenser(client)) return;
        }
        if (config.autoBreakBoats && ticks >= nextAttack && player.getAttackStrengthScale(0.5F) >= 0.99F) {
            nextAttack = ticks + 5;
            attackBoat(client);
        }
    }

    private static boolean canInteract(Minecraft client) {
        return player != null && level != null && client.gameMode != null && player.isAlive()
                && !player.isSpectator() && !player.isPassenger() && !player.isShiftKeyDown()
                && !player.isUsingItem() && client.isWindowActive() && client.gui.overlay() == null;
    }

    private static void attackBoat(Minecraft client) {
        double reach = Math.min(MAX_SCAN_RADIUS, player.entityInteractionRange());
        Vec3 eye = player.getEyePosition();
        level.getEntitiesOfClass(AbstractBoat.class, player.getBoundingBox().inflate(reach), boat ->
                boat.isAlive() && boat.isPickable() && boat.isAttackable() && !boat.isVehicle()
                        && boat.getBoundingBox().distanceToSqr(eye) <= reach * reach
                        && player.isWithinEntityInteractionRange(boat, 0) && player.hasLineOfSight(boat))
                .stream().min(Comparator.comparingDouble(boat -> boat.getBoundingBox().distanceToSqr(eye)))
                .ifPresent(boat -> {
                    client.gameMode.attack(player, boat);
                    player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
                });
    }

    private static boolean hasBoat() {
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            if (singleBoat(player.getInventory().getItem(slot))) return true;
        }
        return false;
    }

    private static boolean singleBoat(ItemStack stack) {
        // Quick transfer moves the entire stack. Vanilla boat and raft items stack to one.
        return stack.getCount() == 1 && stack.getItem() instanceof BoatItem;
    }

    private static boolean openDispenser(Minecraft client) {
        checked.values().removeIf(expiresAt -> expiresAt <= ticks);
        Vec3 eye = player.getEyePosition();
        BlockPos origin = BlockPos.containing(eye);
        double range = Math.min(MAX_SCAN_RADIUS, player.blockInteractionRange());
        int radius = (int) Math.ceil(range);
        BlockHitResult nearest = null;
        double nearestDistance = Double.POSITIVE_INFINITY;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-radius, -radius, -radius), origin.offset(radius, radius, radius))) {
            if (checked.containsKey(pos) || !isDispenser(pos) || !player.isWithinBlockInteractionRange(pos, 0)) continue;
            BlockHitResult hit = visibleFace(pos, eye);
            if (hit == null) continue;
            double distance = eye.distanceToSqr(hit.getLocation());
            if (distance <= range * range && distance < nearestDistance) {
                nearest = hit;
                nearestDistance = distance;
            }
        }
        if (nearest == null) return false;

        BlockPos position = nearest.getBlockPos().immutable();
        checked.put(position, ticks + CHECK_COOLDOWN);
        pending = new Probe(position);
        // The server opens and synchronizes the normal dispenser menu after this use.
        client.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, nearest);
        return true;
    }

    private static boolean isDispenser(BlockPos pos) {
        return level.hasChunkAt(pos) && level.getBlockState(pos).is(Blocks.DISPENSER);
    }

    private static BlockHitResult visibleFace(BlockPos pos, Vec3 eye) {
        var hit = level.clip(new ClipContext(eye, Vec3.atCenterOf(pos), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos) ? hit : null;
    }

    /** A manual use takes precedence over a pending automatic menu request. */
    public static void manualUse() {
        pending = null;
    }

    public static void opened() {
        if (pending == null) return;
        var client = Minecraft.getInstance();
        if (pending.menu == null && client.player == player
                && client.gui.screen() instanceof DispenserScreen screen && screen.getMenu() == player.containerMenu) {
            pending.menu = screen.getMenu();
        } else {
            pending = null;
        }
    }

    public static void receivedContents(int id) {
        if (pending != null && pending.menu != null && pending.menu.containerId == id) {
            pending.synchronizedContents = true;
        }
    }

    private static void finishProbe(Minecraft client, boolean enabled) {
        var probe = pending;
        var menu = probe.menu;
        boolean usable = enabled && canInteract(client) && isDispenser(probe.position)
                && player.isWithinBlockInteractionRange(probe.position, 0);
        if (menu == null) {
            if (!usable || ticks >= probe.expiresAt || client.gui.screen() != null) pending = null;
            return;
        }
        if (!(client.gui.screen() instanceof DispenserScreen screen) || screen.getMenu() != menu
                || player.containerMenu != menu || !menu.getCarried().isEmpty()) {
            pending = null;
            return;
        }
        if (usable && !probe.synchronizedContents && ticks < probe.expiresAt) return;
        pending = null;
        if (usable && probe.synchronizedContents && ticks < probe.expiresAt
                && visibleFace(probe.position, player.getEyePosition()) != null) {
            insertOne(client, menu);
        }
        player.closeContainer();
    }

    private static void insertOne(Minecraft client, DispenserMenu menu) {
        for (int i = 0; i < DISPENSER_SLOTS; i++) {
            if (menu.getSlot(i).hasItem()) return;
        }
        for (int i = DISPENSER_SLOTS; i < menu.slots.size(); i++) {
            var slot = menu.getSlot(i);
            if (slot.container == player.getInventory() && slot.mayPickup(player) && singleBoat(slot.getItem())) {
                client.gameMode.handleContainerInput(menu.containerId, i, 0, ContainerInput.QUICK_MOVE, player);
                return;
            }
        }
    }
}
