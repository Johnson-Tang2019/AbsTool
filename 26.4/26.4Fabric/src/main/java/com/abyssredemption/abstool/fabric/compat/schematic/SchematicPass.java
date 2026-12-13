package com.abyssredemption.abstool.fabric.compat.schematic;

import com.mojang.blaze3d.systems.RenderSystem;
import net.irisshaders.iris.vertices.ImmediateState;

/** Runs the original Litematica draw over the completed shader output. */
public final class SchematicPass {
    private SchematicPass() {}

    public static Runnable capture(Runnable draw) {
        var fog = RenderSystem.getShaderFog();
        return () -> {
            var previousFog = RenderSystem.getShaderFog();
            boolean level = ImmediateState.isRenderingLevel;
            boolean bypass = ImmediateState.bypass;
            ImmediateState.isRenderingLevel = false;
            ImmediateState.bypass = true;
            RenderSystem.setShaderFog(fog);
            try {
                draw.run();
                SchematicAdapter.drawn();
            } catch (RuntimeException error) {
                SchematicAdapter.failed(error);
            } finally {
                RenderSystem.setShaderFog(previousFog);
                ImmediateState.bypass = bypass;
                ImmediateState.isRenderingLevel = level;
            }
        };
    }
}
