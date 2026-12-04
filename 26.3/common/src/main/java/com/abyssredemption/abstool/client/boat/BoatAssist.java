package com.abyssredemption.abstool.client.boat;

import com.abyssredemption.abstool.client.furnace.FurnaceTracker;
import com.abyssredemption.abstool.client.furnace.JadeBridge;
import com.abyssredemption.abstool.client.vault.config.ConfigManager;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.DispenserScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.MenuType;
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
    private static final int MENU_TIMEOUT = 60;
    private static final int JADE_TIMEOUT = 20;
    private static final Map<BlockPos, Long> checked = new HashMap<>();

    private static ClientLevel level;
    private static LocalPlayer player;
    private static long ticks;
    private static long nextScan;
    private static long nextAttack;
    private static long token;
    private static DispenserQuery query;
    private static Probe pending;
    private static Probe manualMenu;

    private record DispenserQuery(BlockPos position, long token, long expiresAt) {}

    private static final class Probe {
        final BlockPos position;
        final long expiresAt;
        final boolean automatic;
        DispenserMenu menu;
        boolean synchronizedContents;
        boolean cancelled;
        JadeDispenser.Contents observed = JadeDispenser.Contents.UNKNOWN;

        Probe(BlockPos position, boolean automatic) {
            this.position = position;
            this.automatic = automatic;
            expiresAt = ticks + MENU_TIMEOUT;
        }
    }

    private BoatAssist() {}

    public static void tick(Minecraft client) {
        if (level != client.level || player != client.player) {
            level = client.level;
            player = client.player;
            checked.clear();
            query = null;
            pending = null;
            manualMenu = null;
            ticks = nextScan = nextAttack = 0;
        }
        ticks++;
        if (manualMenu != null && (player == null || player.containerMenu != manualMenu.menu)) manualMenu = null;
        var config = ConfigManager.get();
        if (query != null && (!config.autoRefillBoatDispensers || !canStartAutomatic(client))) {
            query = null;
        }
        if (pending != null) {
            finishProbe(client, config.autoRefillBoatDispensers);
            return;
        }
        if ((!config.autoBreakBoats && !config.autoRefillBoatDispensers) || !canStartAutomatic(client)) {
            return;
        }
        if (config.autoRefillBoatDispensers && ticks >= nextScan) {
            nextScan = ticks + USE_INTERVAL;
            if (query != null) {
                var contents = FurnaceTracker.INSTANCE.dispenserContents(client, query.position());
                if (contents != JadeDispenser.Contents.UNKNOWN || ticks >= query.expiresAt()) {
                    BlockPos target = query.position();
                    query = null;
                    if ((contents == JadeDispenser.Contents.EMPTY || contents == JadeDispenser.Contents.UNKNOWN)
                            && openDispenser(client, target)) return;
                }
            } else if (hasBoat() && scanDispenser(client)) return;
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

    private static boolean canStartAutomatic(Minecraft client) {
        return canInteract(client) && client.gui.screen() == null && player.containerMenu == player.inventoryMenu
                && !client.options.keyUse.isDown() && !client.options.keyAttack.isDown() && !client.gameMode.isDestroying();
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

    private static boolean scanDispenser(Minecraft client) {
        checked.values().removeIf(expiresAt -> expiresAt <= ticks);
        Vec3 eye = player.getEyePosition();
        BlockPos origin = BlockPos.containing(eye);
        double range = Math.min(MAX_SCAN_RADIUS, player.blockInteractionRange());
        int radius = (int) Math.ceil(range);
        BlockHitResult nearest = null;
        JadeDispenser.Contents nearestContents = JadeDispenser.Contents.UNKNOWN;
        double nearestDistance = Double.POSITIVE_INFINITY;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-radius, -radius, -radius), origin.offset(radius, radius, radius))) {
            if (checked.containsKey(pos) || !isDispenser(pos) || !player.isWithinBlockInteractionRange(pos, 0)) continue;
            var contents = FurnaceTracker.INSTANCE.dispenserContents(client, pos);
            if (contents == JadeDispenser.Contents.OCCUPIED || contents == JadeDispenser.Contents.UNAVAILABLE) continue;
            BlockHitResult hit = visibleFace(pos, eye);
            if (hit == null) continue;
            double distance = eye.distanceToSqr(hit.getLocation());
            // Prefer a known empty dispenser over one that still needs checking.
            if (distance <= range * range && (nearest == null || (contents == nearestContents && distance < nearestDistance)
                    || (contents == JadeDispenser.Contents.EMPTY && nearestContents == JadeDispenser.Contents.UNKNOWN))) {
                nearest = hit;
                nearestContents = contents;
                nearestDistance = distance;
            }
        }
        if (nearest == null) return false;

        BlockPos position = nearest.getBlockPos().immutable();
        checked.put(position, ticks + CHECK_COOLDOWN);
        if (nearestContents == JadeDispenser.Contents.EMPTY) return openDispenser(client, position);
        long requestToken = ++token;
        query = new DispenserQuery(position, requestToken, ticks + JADE_TIMEOUT);
        if (FurnaceTracker.INSTANCE.checkingDispenser(client, position)) return true;
        if (!JadeBridge.requestDispenser(nearest, JadeBridge.BOAT_REQUEST, requestToken)) {
            query = null;
            openDispenser(client, position);
        }
        return true;
    }

    public static void receiveJade(CompoundTag tag) {
        var client = Minecraft.getInstance();
        if (query == null || client.level != level || client.player != player || ticks >= query.expiresAt()
                || !ConfigManager.get().autoRefillBoatDispensers || tag.getLongOr(JadeBridge.BOAT_REQUEST, -1) != query.token()
                || !query.position().equals(JadeDispenser.position(tag))) return;
        var contents = JadeDispenser.read(level, tag);
        var target = query.position();
        query = null;
        FurnaceTracker.INSTANCE.observeDispenser(target, contents);
        if (contents == JadeDispenser.Contents.EMPTY || contents == JadeDispenser.Contents.UNKNOWN) {
            openDispenser(client, target);
        }
    }

    private static boolean openDispenser(Minecraft client, BlockPos pos) {
        if (!canStartAutomatic(client) || !hasBoat() || !isDispenser(pos)
                || !player.isWithinBlockInteractionRange(pos, 0)) return false;
        BlockHitResult hit = visibleFace(pos, player.getEyePosition());
        if (hit == null) return false;
        pending = new Probe(pos, true);
        // The server opens and synchronizes the normal dispenser menu after this use.
        client.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hit);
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
    public static void manualUse(Minecraft client) {
        query = null;
        if (pending != null && pending.automatic) {
            pending.cancelled = true;
            return;
        }
        pending = null;
        var config = ConfigManager.get();
        if (client.player != player || client.level != level || (!config.trackEmptyDispensers && !config.autoRefillBoatDispensers)
                || !canInteract(client) || client.gameMode.isDestroying()
                || !(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK
                || !isDispenser(hit.getBlockPos()) || !player.isWithinBlockInteractionRange(hit.getBlockPos(), 0)) return;
        pending = new Probe(hit.getBlockPos().immutable(), false);
    }

    public static boolean openInBackground(MenuType<?> type, int id) {
        var client = Minecraft.getInstance();
        if (pending == null || !pending.automatic || pending.menu != null
                || client.player != player || client.level != level || type != MenuType.GENERIC_3x3) return false;
        if (pending.cancelled || !ConfigManager.get().autoRefillBoatDispensers
                || client.gui.screen() != null || player.containerMenu != player.inventoryMenu) {
            pending = null;
            client.getConnection().send(new ServerboundContainerClosePacket(id));
            return true;
        }
        // Use the normal client menu for server synchronization without creating a Screen.
        pending.menu = MenuType.GENERIC_3x3.create(id, player.getInventory());
        player.containerMenu = pending.menu;
        return true;
    }

    public static void opened() {
        manualMenu = null;
        if (pending == null) return;
        var client = Minecraft.getInstance();
        if (pending.menu == null && client.player == player
                && client.gui.screen() instanceof DispenserScreen screen && screen.getMenu() == player.containerMenu) {
            pending.menu = screen.getMenu();
            if (!pending.automatic) manualMenu = pending;
        } else {
            pending = null;
        }
    }

    public static void receivedContents(int id) {
        if (manualMenu != null && manualMenu.menu.containerId == id) manualMenu.synchronizedContents = true;
        manualContentsChanged(id);
        if (pending != null && pending.menu != null && pending.menu.containerId == id) {
            pending.synchronizedContents = true;
            finishProbe(Minecraft.getInstance(), ConfigManager.get().autoRefillBoatDispensers);
        }
    }

    public static void manualContentsChanged(int id) {
        var client = Minecraft.getInstance();
        if (manualMenu == null || !manualMenu.synchronizedContents || manualMenu.menu.containerId != id
                || client.player != player || client.level != level || player.containerMenu != manualMenu.menu) return;
        var contents = readMenu(manualMenu.menu);
        if (manualMenu.observed != contents) {
            manualMenu.observed = contents;
            FurnaceTracker.INSTANCE.observeDispenser(manualMenu.position, contents);
        }
    }

    private static void finishProbe(Minecraft client, boolean enabled) {
        var probe = pending;
        var menu = probe.menu;
        boolean usable = !probe.cancelled && client.level == level && client.player == player
                && canInteract(client) && isDispenser(probe.position)
                && player.isWithinBlockInteractionRange(probe.position, 0);
        if (menu == null) {
            if (ticks >= probe.expiresAt || (!probe.automatic && (!usable || client.gui.screen() != null))) pending = null;
            return;
        }
        if (client.player != player || client.level != level || player.containerMenu != menu) {
            pending = null;
            return;
        }
        boolean expectedScreen = probe.automatic ? client.gui.screen() == null
                : client.gui.screen() instanceof DispenserScreen screen && screen.getMenu() == menu;
        usable &= expectedScreen && menu.getCarried().isEmpty();
        if (usable && !probe.synchronizedContents && ticks < probe.expiresAt) return;
        pending = null;
        if (usable && probe.synchronizedContents && ticks < probe.expiresAt
                && visibleFace(probe.position, player.getEyePosition()) != null) {
            var contents = readMenu(menu);
            if (enabled && contents == JadeDispenser.Contents.EMPTY) {
                insertOne(client, menu);
                contents = readMenu(menu);
            }
            FurnaceTracker.INSTANCE.observeDispenser(probe.position, contents);
        }
        if (probe.automatic) {
            client.getConnection().send(new ServerboundContainerClosePacket(menu.containerId));
            player.containerMenu = player.inventoryMenu;
        }
    }

    private static JadeDispenser.Contents readMenu(DispenserMenu menu) {
        for (int i = 0; i < DISPENSER_SLOTS; i++) {
            if (menu.getSlot(i).hasItem()) return JadeDispenser.Contents.OCCUPIED;
        }
        return JadeDispenser.Contents.EMPTY;
    }

    private static void insertOne(Minecraft client, DispenserMenu menu) {
        for (int i = DISPENSER_SLOTS; i < menu.slots.size(); i++) {
            var slot = menu.getSlot(i);
            if (slot.container == player.getInventory() && slot.mayPickup(player) && singleBoat(slot.getItem())) {
                client.gameMode.handleContainerInput(menu.containerId, i, 0, ContainerInput.QUICK_MOVE, player);
                return;
            }
        }
    }
}
