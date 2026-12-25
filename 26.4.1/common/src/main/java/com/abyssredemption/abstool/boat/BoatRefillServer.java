package com.abyssredemption.abstool.boat;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The server owns both inventories and validates each requested transfer. */
public final class BoatRefillServer {
    private static final Map<ServerPlayer, Long> lastBatch = new WeakHashMap<>();
    private static final Method jadeReach = findJadeReach();

    private BoatRefillServer() {}

    public static BoatRefillPayload.Result refill(ServerPlayer player, BoatRefillPayload.Request request,
                                                   BiPredicate<ServerPlayer, BlockHitResult> allowsInteraction) {
        var level = player.level();
        var inventory = player.getInventory();
        if (request.positions().size() > BoatRefillPayload.MAX_TARGETS
                || !request.dimension().equals(level.dimension().identifier())
                || !player.isAlive() || player.isSpectator() || player.isPassenger() || player.isShiftKeyDown()
                || player.isUsingItem() || player.containerMenu != player.inventoryMenu
                || !acceptBatch(player, request.id())) {
            return new BoatRefillPayload.Result(request.id(), List.of(), List.of());
        }
        Vec3 eye = player.getEyePosition();
        List<BlockPos> occupied = new ArrayList<>();
        List<BlockPos> unavailable = new ArrayList<>();
        boolean changed = false;
        for (BlockPos pos : new LinkedHashSet<>(request.positions())) {
            if (!level.isInWorldBounds(pos)
                    || !level.getWorldBorder().isWithinBounds(pos) || !level.hasChunkAt(pos)
                    || !level.getChunkSource().chunkMap.isChunkTracked(player, pos.getX() >> 4, pos.getZ() >> 4)
                    || !inRange(player, pos, eye)
                    || !player.mayInteract(level, pos) || !level.getBlockState(pos).is(Blocks.DISPENSER)
                    || !(level.getBlockEntity(pos) instanceof DispenserBlockEntity dispenser)
                    || dispenser.getLootTable() != null) {
                unavailable.add(pos);
                continue;
            }

            Vec3 center = Vec3.atCenterOf(pos);
            Direction side = Direction.getApproximateNearest(eye.subtract(center));
            var hit = new BlockHitResult(center.add(side.getUnitVec3().scale(0.5)), side, pos, false);
            if (!allowsInteraction.test(player, hit) || player.containerMenu != player.inventoryMenu
                    || player.level() != level || level.getBlockEntity(pos) != dispenser
                    || dispenser.getLootTable() != null || !dispenser.canOpen(player)) {
                unavailable.add(pos);
                continue;
            }
            if (dispenser.isEmpty()) {
                int slot = nextBoat(inventory);
                if (slot == Inventory.INVENTORY_SIZE) break;
                dispenser.setItem(0, inventory.removeItem(slot, 1));
                changed = true;
            }
            occupied.add(pos);
        }
        if (changed) player.inventoryMenu.broadcastChanges();
        return new BoatRefillPayload.Result(request.id(), List.copyOf(occupied), List.copyOf(unavailable));
    }

    private static boolean inRange(ServerPlayer player, BlockPos pos, Vec3 eye) {
        if (new AABB(pos).distanceToSqr(eye) <= BoatRefillPayload.MAX_RADIUS * BoatRefillPayload.MAX_RADIUS
                && player.isWithinBlockInteractionRange(pos, 0)) return true;
        if (jadeReach == null) return false;
        try {
            // Distant targets must satisfy Jade's actual server-side query distance.
            return Boolean.FALSE.equals(jadeReach.invoke(null, player, pos, player.blockInteractionRange()));
        } catch (ReflectiveOperationException | LinkageError e) {
            return false;
        }
    }

    private static Method findJadeReach() {
        try {
            return Class.forName("snownee.jade.Jade").getMethod("isOutOfReach", ServerPlayer.class, BlockPos.class, double.class);
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }

    public static boolean singleBoat(ItemStack stack) {
        return stack.getCount() == 1 && stack.getItem() instanceof BoatItem;
    }

    private static int nextBoat(Inventory inventory) {
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            if (singleBoat(inventory.getItem(slot))) return slot;
        }
        return Inventory.INVENTORY_SIZE;
    }

    private static synchronized boolean acceptBatch(ServerPlayer player, long id) {
        Long previous = lastBatch.get(player);
        if (previous != null && id <= previous) return false;
        lastBatch.put(player, id);
        return true;
    }
}
