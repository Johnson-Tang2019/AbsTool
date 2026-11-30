package com.abyssredemption.abstool.verification;

import com.abyssredemption.abstool.client.schematic.SchematicShaderConfig.Mode;
import com.abyssredemption.abstool.client.schematic.SchematicShaderStatus;
import com.abyssredemption.abstool.client.vault.config.ConfigManager;
import fi.dy.masa.litematica.config.Configs;
import fi.dy.masa.litematica.data.DataManager;
import fi.dy.masa.litematica.schematic.LitematicaSchematic;
import fi.dy.masa.litematica.schematic.placement.SchematicPlacement;
import fi.dy.masa.litematica.selection.AreaSelection;
import fi.dy.masa.litematica.selection.Box;
import fi.dy.masa.litematica.world.SchematicWorldHandler;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.irisshaders.iris.api.v0.IrisApi;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

/** Captures real Litematica block meshes with the shader pack still enabled. */
public final class SchematicVideoTest implements FabricClientGameTest {
    private static final BlockPos SOURCE = new BlockPos(12, 101, 2);
    private static final BlockPos TARGET = new BlockPos(-3, 101, 1);

    @Override public void runTest(ClientGameTestContext context) {
        boolean video = Boolean.getBoolean("abstool.schematicVideo");
        try (var server = context.worldBuilder().createServer();var connection = server.connect()) {
            server.runCommand("gamemode spectator @a");
            server.runCommand("tp @a 0.5 104 -10.5 0 0");
            server.runCommand("fill -24 99 -20 23 100 20 grass_block");
            server.runCommand("fill -24 101 -20 23 108 20 air");
            server.runCommand("fill 12 101 2 17 101 6 polished_andesite");
            server.runCommand("fill 12 102 2 12 105 6 bricks");
            server.runCommand("fill 17 102 2 17 105 6 bricks");
            server.runCommand("fill 12 105 2 17 105 6 dark_oak_planks");
            server.runCommand("fill 13 105 3 16 105 5 cyan_stained_glass");
            server.runCommand("fill 13 102 6 16 104 6 blue_stained_glass");
            server.runCommand("setblock 12 104 1 lantern");
            server.runCommand("setblock 17 104 1 lantern");
            server.runCommand("fill -1 101 3 1 102 3 mossy_stone_bricks");
            server.runCommand("time set 3300");
            server.runCommand("weather clear");
            server.runCommand("tick freeze");
            context.waitFor(client -> client.level != null && client.level.getBlockState(SOURCE).is(Blocks.POLISHED_ANDESITE), 400);
            context.runOnClient(client -> {
                if (!IrisApi.getInstance().isShaderPackInUse()) throw new AssertionError("Expected an active Iris shader pack");
                var settings = ConfigManager.get().schematicShaderCompat;
                settings.mode = Mode.OFF;
                settings.opacityMultiplier = 1.0;
                if (!client.gui.hud.isHidden()) client.gui.hud.toggle();
                var area = new AreaSelection();
                area.setName("Projection pavilion");
                area.addSubRegionBox(new Box(SOURCE, new BlockPos(17, 105, 6), "pavilion"), false);
                var schematic = LitematicaSchematic.createFromWorld(client.level, area,
                        new LitematicaSchematic.SchematicSaveInfo(false, true), "Ab's Tool", message -> { throw new AssertionError(message); });
                if (schematic == null) throw new AssertionError("No schematic created");
                DataManager.getSchematicPlacementManager().addSchematicPlacement(
                        SchematicPlacement.createFor(schematic, TARGET, "Projection pavilion", true, true), false);
                Configs.Visuals.ENABLE_RENDERING.setBooleanValue(true);
                Configs.Visuals.ENABLE_SCHEMATIC_RENDERING.setBooleanValue(true);
                Configs.Visuals.ENABLE_SCHEMATIC_BLOCKS.setBooleanValue(true);
                Configs.Visuals.ENABLE_SCHEMATIC_OVERLAY.setBooleanValue(false);
                Configs.Visuals.RENDER_BLOCKS_AS_TRANSLUCENT.setBooleanValue(true);
            });
            context.waitFor(client -> SchematicWorldHandler.getSchematicWorld() != null
                    && SchematicWorldHandler.getSchematicWorld().getBlockState(TARGET).is(Blocks.POLISHED_ANDESITE), 400);
            camera(context, -0.35);
            context.waitTicks(45);
            context.takeScreenshot("shader-off-adapter");
            context.runOnClient(client -> ConfigManager.get().schematicShaderCompat.mode = Mode.AUTO);
            context.waitFor(client -> SchematicShaderStatus.get().draws() > 0, 180);
            context.waitTicks(25);
            context.takeScreenshot("shader-on-adapter");
            if (video) {
                for (int i = 0; i < 96; i++) {
                    camera(context, -0.35 + i * 0.009);
                    context.waitTicks(1);
                    context.takeScreenshot(String.format(java.util.Locale.ROOT, "projection-frame-%04d", i));
                }
            }
            var status = context.computeOnClient(client -> SchematicShaderStatus.get());
            if (status.state() != SchematicShaderStatus.State.ACTIVE || status.draws() == 0) throw new AssertionError(status);
            System.out.println("ABSTOOL_SCHEMATIC_VIDEO_PASS " + status);
        }
    }

    private static void camera(ClientGameTestContext context, double angle) {
        context.runOnClient(client -> {
            double x = Math.sin(angle) * 11;
            double z = 3.5 - Math.cos(angle) * 11;
            double y = 104.75;
            float yaw = (float)Math.toDegrees(Math.atan2(x, 3.5 - z));
            float pitch = (float)Math.toDegrees(Math.atan2(y + client.player.getEyeHeight() - 103.5, 11));
            client.player.snapTo(x, y, z, yaw, pitch);
        });
    }
}
