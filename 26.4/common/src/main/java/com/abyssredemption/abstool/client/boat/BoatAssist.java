package com.abyssredemption.abstool.client.boat;

import com.abyssredemption.abstool.boat.BoatRefillPayload;
import com.abyssredemption.abstool.boat.BoatRefillServer;
import com.abyssredemption.abstool.client.furnace.FurnaceTracker;
import com.abyssredemption.abstool.client.furnace.JadeBridge;
import com.abyssredemption.abstool.client.vault.config.ConfigManager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.DispenserScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DispenserMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public final class BoatAssist {
    private static final int DISPENSER_SLOTS = 9;
    private static final int MAX_SCAN_RADIUS = BoatRefillPayload.MAX_RADIUS;
    private static final int CHECK_COOLDOWN = 60;
    private static final int MENU_TIMEOUT = 60;
    private static final int BACKGROUND_MENU_TIMEOUT = 30;
    private static final int REFILL_RETRY_DELAY = 100;
    private static final int JADE_TIMEOUT = 6;
    private static final int MAX_JADE_QUERIES = 4;
    private static final Direction[] FACES = Direction.values();
    private static final Map<BlockPos, Long> checked = new HashMap<>();
    private static final Map<BlockPos, DispenserQuery> queries = new HashMap<>();
    private static final Map<BlockPos, Long> retryAfter = new HashMap<>();

    private static ClientLevel level;
    private static LocalPlayer player;
    private static long ticks;
    private static long nextAttack;
    private static long token;
    private static long remoteRetryAt;
    private static RemoteBatch remoteBatch;
    private static BooleanSupplier canSendRemote = () -> false;
    private static Consumer<BoatRefillPayload.Request> sendRemote = request -> {};
    private static Probe pending;
    private static Probe manualMenu;

    private record DispenserQuery(long token, long expiresAt, boolean completed) {}
    private record Candidate(BlockHitResult hit, double distance, boolean empty) {}
    private record RemoteBatch(long id, long expiresAt, Set<BlockPos> positions) {}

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
            expiresAt = ticks + (automatic ? BACKGROUND_MENU_TIMEOUT : MENU_TIMEOUT);
        }
    }

    private BoatAssist() {}

    public static void installRemote(BooleanSupplier available, Consumer<BoatRefillPayload.Request> send) {
        canSendRemote = available;
        sendRemote = send;
    }

    public static void tick(Minecraft client) {
        if (level != client.level || player != client.player) {
            level = client.level;
            player = client.player;
            checked.clear();
            queries.clear();
            retryAfter.clear();
            pending = null;
            manualMenu = null;
            remoteBatch = null;
            remoteRetryAt = 0;
            ticks = nextAttack = 0;
        }
        ticks++;
        if (manualMenu != null && (player == null || player.containerMenu != manualMenu.menu)) manualMenu = null;
        var config = ConfigManager.get();
        if (!config.autoRefillBoatDispensers) {
            queries.clear();
            remoteBatch = null;
            retryAfter.clear();
        }
        if (!retryAfter.isEmpty()) retryAfter.values().removeIf(expiresAt -> expiresAt <= ticks);
        if (pending != null) {
            finishProbe(client, config.autoRefillBoatDispensers);
            return;
        }
        if ((!config.autoBreakBoats && !config.autoRefillBoatDispensers) || !canStartAutomatic(client)) {
            return;
        }
        if (config.autoRefillBoatDispensers && hasBoat() && refill(client)) return;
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
            if (BoatRefillServer.singleBoat(player.getInventory().getItem(slot))) return true;
        }
        return false;
    }

    private static boolean refill(Minecraft client) {
        if (remoteBatch != null && ticks >= remoteBatch.expiresAt()) {
            remoteBatch.positions().forEach(checked::remove);
            remoteBatch = null;
            remoteRetryAt = ticks + CHECK_COOLDOWN;
        }
        if (ticks >= remoteRetryAt && canSendRemote.getAsBoolean()) return refillRemote(client);
        return scanDispenser(client);
    }

    private static boolean refillRemote(Minecraft client) {
        if (remoteBatch != null) return true;
        checked.values().removeIf(expiresAt -> expiresAt <= ticks);
        Vec3 eye = player.getEyePosition();
        var tracker = FurnaceTracker.INSTANCE;
        var targets = new LinkedHashSet<BlockPos>();
        tracker.confirmedEmptyDispensers(client).stream()
                .filter(pos -> !retryAfter.containsKey(pos))
                .sorted(Comparator.comparingDouble(pos -> eye.distanceToSqr(Vec3.atCenterOf(pos))))
                .limit(BoatRefillPayload.MAX_TARGETS).forEach(targets::add);
        queries.forEach((pos, query) -> {
            if (targets.size() < BoatRefillPayload.MAX_TARGETS && query.token() < 0
                    && !retryAfter.containsKey(pos) && isDispenser(pos)) targets.add(pos);
        });
        double range = Math.min(MAX_SCAN_RADIUS, player.blockInteractionRange());
        int radius = (int) Math.ceil(range);
        BlockPos origin = BlockPos.containing(eye);
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-radius, -radius, -radius), origin.offset(radius, radius, radius))) {
            if (targets.size() == BoatRefillPayload.MAX_TARGETS) break;
            if (checked.containsKey(pos) || retryAfter.containsKey(pos) || !isDispenser(pos) || !player.isWithinBlockInteractionRange(pos, 0)
                    || new AABB(pos).distanceToSqr(eye) > range * range) continue;
            var contents = tracker.dispenserContents(client, pos);
            if (contents != JadeDispenser.Contents.OCCUPIED && contents != JadeDispenser.Contents.UNAVAILABLE) {
                targets.add(pos.immutable());
            }
        }
        if (targets.isEmpty()) return false;

        for (BlockPos pos : targets) {
            checked.put(pos, ticks + CHECK_COOLDOWN);
            queries.remove(pos);
        }
        long id = ++token;
        remoteBatch = new RemoteBatch(id, ticks + MENU_TIMEOUT, new HashSet<>(targets));
        sendRemote.accept(new BoatRefillPayload.Request(id, level.dimension().identifier(), List.copyOf(targets)));
        return true;
    }

    public static void remoteResult(BoatRefillPayload.Result result) {
        var client = Minecraft.getInstance();
        if (remoteBatch == null || result.id() != remoteBatch.id() || client.level != level || client.player != player) return;
        var requested = remoteBatch.positions();
        remoteBatch = null;
        for (BlockPos pos : result.occupied()) {
            if (requested.remove(pos)) {
                retryAfter.remove(pos);
                FurnaceTracker.INSTANCE.observeDispenser(pos, JadeDispenser.Contents.OCCUPIED);
            }
        }
        for (BlockPos pos : result.unavailable()) {
            if (requested.remove(pos)) {
                retryAfter.put(pos, ticks + REFILL_RETRY_DELAY);
                FurnaceTracker.INSTANCE.observeDispenser(pos, JadeDispenser.Contents.UNAVAILABLE);
            }
        }
        requested.forEach(checked::remove);
    }

    private static boolean scanDispenser(Minecraft client) {
        checked.values().removeIf(expiresAt -> expiresAt <= ticks);
        Vec3 eye = player.getEyePosition();
        BlockHitResult aimed = client.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                ? hit : null;
        queries.keySet().removeIf(pos -> !isDispenser(pos) || !player.isWithinBlockInteractionRange(pos, 0)
                || visibleFace(pos, eye, aimed) == null);
        BlockPos origin = BlockPos.containing(eye);
        double range = Math.min(MAX_SCAN_RADIUS, player.blockInteractionRange());
        int radius = (int) Math.ceil(range);
        var candidates = new ArrayList<Candidate>();
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-radius, -radius, -radius), origin.offset(radius, radius, radius))) {
            if (retryAfter.containsKey(pos) || !isDispenser(pos) || !player.isWithinBlockInteractionRange(pos, 0)) continue;
            var contents = FurnaceTracker.INSTANCE.dispenserContents(client, pos);
            if (checked.containsKey(pos) && contents != JadeDispenser.Contents.EMPTY) continue;
            var preview = queries.get(pos);
            boolean fired = preview != null && preview.token() < 0;
            if (!fired && (contents == JadeDispenser.Contents.OCCUPIED || contents == JadeDispenser.Contents.UNAVAILABLE)) {
                queries.remove(pos);
                continue;
            }
            BlockHitResult hit = visibleFace(pos, eye, aimed);
            if (hit == null) continue;
            double distance = eye.distanceToSqr(hit.getLocation());
            if (distance <= range * range) {
                candidates.add(new Candidate(hit, distance, contents == JadeDispenser.Contents.EMPTY));
            }
        }
        candidates.sort(Comparator.comparing(Candidate::empty).reversed().thenComparingDouble(Candidate::distance));
        for (Candidate candidate : candidates) {
            BlockPos pos = candidate.hit().getBlockPos().immutable();
            var query = queries.get(pos);
            if (!candidate.empty() && query == null && queries.size() < MAX_JADE_QUERIES) {
                long requestToken = ++token;
                if (FurnaceTracker.INSTANCE.checkingDispenser(client, pos)
                        || JadeBridge.requestDispenser(candidate.hit(), JadeBridge.BOAT_REQUEST, requestToken)) {
                    queries.put(pos, new DispenserQuery(requestToken, ticks + JADE_TIMEOUT, false));
                    continue;
                }
            } else if (!candidate.empty() && (query == null || (!query.completed() && ticks < query.expiresAt()))) {
                continue;
            }
            queries.remove(pos);
            checked.put(pos, ticks + CHECK_COOLDOWN);
            if (openDispenser(client, candidate.hit())) return true;
        }
        return false;
    }

    public static void receiveJade(CompoundTag tag) {
        var client = Minecraft.getInstance();
        BlockPos pos = JadeDispenser.position(tag);
        var query = queries.get(pos);
        if (query == null || query.completed() || client.level != level || client.player != player
                || !ConfigManager.get().autoRefillBoatDispensers || tag.getLongOr(JadeBridge.BOAT_REQUEST, -1) != query.token()) return;
        var contents = JadeDispenser.read(level, tag);
        FurnaceTracker.INSTANCE.observeDispenser(pos, contents);
        if (contents == JadeDispenser.Contents.OCCUPIED || contents == JadeDispenser.Contents.UNAVAILABLE) {
            queries.remove(pos);
            checked.put(pos, ticks + CHECK_COOLDOWN);
        } else {
            queries.put(pos, new DispenserQuery(query.token(), query.expiresAt(), true));
        }
        if (pending == null && canStartAutomatic(client) && hasBoat()) refill(client);
    }

    public static void dispenserFired(BlockPos pos) {
        var client = Minecraft.getInstance();
        if (client.level != level || client.player != player || player == null || level == null || !isDispenser(pos)) return;
        var config = ConfigManager.get();
        var tracker = FurnaceTracker.INSTANCE;
        boolean tracked = tracker.dispenserContents(client, pos) != JadeDispenser.Contents.UNKNOWN;
        if (config.trackEmptyDispensers) tracker.invalidateDispenser(pos);
        if (config.autoRefillBoatDispensers && (player.isWithinBlockInteractionRange(pos, 0)
                || (tracked && canSendRemote.getAsBoolean()))) {
            checked.remove(pos);
            if (remoteBatch != null) remoteBatch.positions().remove(pos);
            // A real activation can make a cached nonempty preview obsolete.
            // Read the synchronized inventory directly before attempting another refill.
            queries.put(pos.immutable(), new DispenserQuery(-1, ticks, true));
        }
    }

    private static boolean openDispenser(Minecraft client, BlockHitResult hit) {
        if (!canStartAutomatic(client) || !hasBoat()) return false;
        pending = new Probe(hit.getBlockPos().immutable(), true);
        // The server opens and synchronizes the normal dispenser menu after this use.
        client.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hit);
        return true;
    }

    private static boolean isDispenser(BlockPos pos) {
        return level.hasChunkAt(pos) && level.getBlockState(pos).is(Blocks.DISPENSER);
    }

    public static Set<BlockPos> failedRefills(Minecraft client) {
        if (retryAfter.isEmpty() || client.level != level || client.player != player || player == null) return Set.of();
        Set<BlockPos> positions = new HashSet<>();
        retryAfter.forEach((pos, expiresAt) -> {
            if (ticks < expiresAt && player.isWithinBlockInteractionRange(pos, 0) && isDispenser(pos)) positions.add(pos);
        });
        return positions;
    }

    private static BlockHitResult visibleFace(BlockPos pos, Vec3 eye, BlockHitResult aimed) {
        Vec3 center = Vec3.atCenterOf(pos);
        if (aimed != null && aimed.getBlockPos().equals(pos)) {
            var hit = clipDispenser(pos, eye, aimed.getLocation().lerp(center, 0.01));
            if (hit != null) return hit;
        }
        var hit = clipDispenser(pos, eye, center);
        if (hit != null) return hit;
        Vec3 eyeOffset = eye.subtract(center);
        for (var face : FACES) {
            var normal = face.getUnitVec3();
            if (eyeOffset.dot(normal) <= 0.5) continue;
            hit = clipDispenser(pos, eye, center.add(normal.scale(0.499)));
            if (hit != null) return hit;
        }
        return null;
    }

    private static BlockHitResult clipDispenser(BlockPos pos, Vec3 eye, Vec3 target) {
        var hit = level.clip(new ClipContext(eye, target, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos) ? hit : null;
    }

    /** A manual use takes precedence over a pending automatic menu request. */
    public static void manualUse(Minecraft client) {
        queries.clear();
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
            boolean chain = pending.automatic && !pending.cancelled;
            pending.synchronizedContents = true;
            var client = Minecraft.getInstance();
            boolean enabled = ConfigManager.get().autoRefillBoatDispensers;
            finishProbe(client, enabled);
            if (chain && enabled && pending == null && canStartAutomatic(client) && hasBoat()) refill(client);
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
            if (contents == JadeDispenser.Contents.OCCUPIED) retryAfter.remove(manualMenu.position);
            if (contents == JadeDispenser.Contents.EMPTY) checked.remove(manualMenu.position);
        }
    }

    private static void finishProbe(Minecraft client, boolean enabled) {
        var probe = pending;
        var menu = probe.menu;
        boolean usable = !probe.cancelled && client.level == level && client.player == player
                && canInteract(client) && isDispenser(probe.position)
                && player.isWithinBlockInteractionRange(probe.position, 0);
        if (menu == null) {
            if (ticks >= probe.expiresAt || (!probe.automatic && (!usable || client.gui.screen() != null))) {
                if (enabled && usable && probe.automatic) retryAfter.put(probe.position, ticks + REFILL_RETRY_DELAY);
                pending = null;
            }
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
        JadeDispenser.Contents contents = JadeDispenser.Contents.UNKNOWN;
        if (usable && probe.synchronizedContents && ticks < probe.expiresAt) {
            contents = readMenu(menu);
            if (enabled && contents == JadeDispenser.Contents.EMPTY) {
                insertOne(client, menu);
                contents = readMenu(menu);
            }
            FurnaceTracker.INSTANCE.observeDispenser(probe.position, contents);
        }
        if (contents == JadeDispenser.Contents.OCCUPIED) {
            retryAfter.remove(probe.position);
        } else if (enabled && usable && probe.automatic) {
            retryAfter.put(probe.position, ticks + REFILL_RETRY_DELAY);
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
            if (slot.container == player.getInventory() && slot.mayPickup(player) && BoatRefillServer.singleBoat(slot.getItem())) {
                client.gameMode.handleContainerInput(menu.containerId, i, 0, ContainerInput.QUICK_MOVE, player);
                return;
            }
        }
    }
}
