package com.abyssredemption.abstool.fabric.compat.schematic.mixin;

import com.abyssredemption.abstool.fabric.compat.schematic.SchematicAdapter;
import com.abyssredemption.abstool.fabric.compat.schematic.SchematicPass;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.renderpearl.api.textures.GpuSampler;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import net.minecraft.util.profiling.ProfilerFiller;
import org.spongepowered.asm.mixin.Mixin;
import fi.dy.masa.litematica.render.schematic.ChunkRenderBatchDrawLegacy;

@Mixin(ChunkRenderBatchDrawLegacy.class)
public class SchematicDrawMixin {
    @WrapMethod(method = "draw")
    private void collectSchematic(LevelTargetBundle target, ChunkSectionLayerGroup group, GpuSampler sampler,
                                  ProfilerFiller profiler, Operation<Void> original) {
        if (!SchematicAdapter.active()) { original.call(target, group, sampler, profiler); return; }
        if (!net.irisshaders.iris.api.v0.IrisApi.getInstance().isRenderingShadowPass()) {
            var batch = (ChunkRenderBatchDrawLegacy) (Object) this;
            var main = target.main.get();
            var output = new LevelTargetBundle();
            output.main = () -> main;
            SchematicAdapter.enqueue(group, SchematicPass.capture(() -> {
                original.call(output, group, sampler, profiler);
                for (var layer : group.layers()) {
                    SchematicAdapter.frameIndices += batch.drawData().getOrDefault(layer, java.util.List.of()).stream()
                            .mapToLong(draw -> draw.indexCount()).sum();
                }
            }));
        }
    }
}
