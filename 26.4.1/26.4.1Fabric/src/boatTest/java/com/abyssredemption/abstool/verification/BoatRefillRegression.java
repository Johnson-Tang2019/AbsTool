package com.abyssredemption.abstool.verification;

import com.abyssredemption.abstool.client.boat.BoatAssist;
import com.abyssredemption.abstool.client.boat.JadeDispenser;
import com.abyssredemption.abstool.client.furnace.FurnaceTracker;
import com.abyssredemption.abstool.client.vault.config.ConfigManager;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.DispenserScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.phys.Vec3;

public final class BoatRefillRegression implements FabricClientGameTest {
    private static final BlockPos REJECTED = new BlockPos(0, 101, 2);
    private static final BlockPos SIDE_VISIBLE = new BlockPos(2, 101, 1);
    private static final BlockPos OBSTRUCTION = new BlockPos(1, 101, 0);

    @Override
    public void runTest(ClientGameTestContext context) {
        var rejected = new AtomicInteger();
        var screens = new AtomicInteger();
        ScreenEvents.BEFORE_INIT.register((client, screen, width, height) -> {
            if (screen instanceof DispenserScreen) screens.incrementAndGet();
        });
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (!world.isClientSide() && hit.getBlockPos().equals(REJECTED)) {
                rejected.incrementAndGet();
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });
        try (var server = context.worldBuilder().createServer(); var connection = server.connect()) {
            server.runCommand("fill -12 99 -12 12 99 12 stone");
            server.runCommand("fill -12 100 -12 12 104 12 air");
            server.runCommand("gamemode survival @a");
            server.runCommand("tp @a 0.5 100 0.8 180 0");
            server.runCommand("setblock 0 101 2 dispenser");
            server.runCommand("setblock 2 101 1 dispenser");
            server.runCommand("setblock 1 101 0 stone");
            server.runCommand("clear @a");
            server.runCommand("give @a oak_boat 4");
            context.waitFor(client -> client.level != null && client.player != null && client.gui.screen() == null
                    && client.level.getBlockState(OBSTRUCTION).is(Blocks.STONE)
                    && client.player.getInventory().countItem(Items.OAK_BOAT) == 4, 200);
            context.runOnClient(client -> {
                var hit = client.level.clip(new ClipContext(client.player.getEyePosition(), Vec3.atCenterOf(SIDE_VISIBLE),
                        ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, client.player));
                require(hit.getBlockPos().equals(OBSTRUCTION), "Center ray is not obstructed");
                BoatAssist.installRemote(() -> false, request -> { throw new AssertionError("Remote refill requested"); });
                ConfigManager.get().trackEmptyDispensers = true;
            });
            if (FabricLoader.getInstance().isModLoaded("jade")) {
                context.waitFor(client -> FurnaceTracker.INSTANCE.dispenserContents(client, REJECTED) == JadeDispenser.Contents.EMPTY, 200);
            }
            context.runOnClient(client -> ConfigManager.get().autoRefillBoatDispensers = true);
            context.waitFor(client -> hasRedBox(client) && client.player.getInventory().countItem(Items.OAK_BOAT) == 3, 75);
            context.waitTicks(2);
            server.runOnServer(s -> {
                var blocked = (DispenserBlockEntity) s.overworld().getBlockEntity(REJECTED);
                var permitted = (DispenserBlockEntity) s.overworld().getBlockEntity(SIDE_VISIBLE);
                boolean boat = false;
                for (int i = 0; i < permitted.getContainerSize(); i++) boat |= permitted.getItem(i).is(Items.OAK_BOAT);
                require(blocked.isEmpty() && boat, "Server inventory does not reflect the visible refill");
            });
            require(rejected.get() == 1, "Rejected target retried before the next dispenser filled");
            require(screens.get() == 0, "A dispenser screen opened");
            server.runCommand("tp @a 9.5 100 0.8");
            context.waitFor(client -> client.player.getX() > 8 && !hasRedBox(client), 30);
            context.runOnClient(client -> ConfigManager.get().autoRefillBoatDispensers = false);
            System.out.println("ABSTOOL_BOAT_REFILL_REGRESSION_PASS: blocked center, failed target skipped and red inside range, no screens");
        }
    }

    private static boolean hasRedBox(Minecraft client) {
        return FurnaceTracker.INSTANCE.extract(client).boxes().targets().stream().anyMatch(target ->
                target.x() == REJECTED.getX() && target.y() == REJECTED.getY() && target.z() == REJECTED.getZ()
                        && target.color() == 0xFFFF5555);
    }

    private static void require(boolean assertion, String message) {
        if (!assertion) throw new AssertionError(message);
    }
}
