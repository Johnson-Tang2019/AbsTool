package com.abyssredemption.abstool.fabric.compat.schematic;

import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.blaze3d.pipeline.RenderTarget;
import fi.dy.masa.litematica.render.schematic.ChunkRenderBatchDraw;
import fi.dy.masa.litematica.render.schematic.ChunkRenderLayers;
import net.irisshaders.iris.vertices.ImmediateState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import java.util.List;
import java.util.Optional;
import java.util.OptionalDouble;

/** Consumes only this frame's upstream draw records; owns no persistent GPU buffers. */
public final class SchematicPass {
    public static void draw(ChunkRenderBatchDraw batch, RenderTarget target,
                            ChunkSectionLayerGroup group, GpuSampler sampler) {
        boolean level = ImmediateState.isRenderingLevel;
        boolean bypass = ImmediateState.bypass;
        ImmediateState.isRenderingLevel = false;
        ImmediateState.bypass = true;
        try {
            var client = Minecraft.getInstance();
            var indices = RenderSystem.getSequentialBuffer(PrimitiveTopology.QUADS);
            var indexBuffer = batch.maxIndicesRequired() == 0 ? null : indices.getBuffer(batch.maxIndicesRequired());
            try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                    () -> "abstool:schematic/" + group.name(), target.getColorTextureView(), Optional.empty(),
                    target.getDepthTextureView(), OptionalDouble.empty())) {
                RenderSystem.bindDefaultUniforms(pass);
                // 26.3 renamed the terrain uniform while Litematica retained the accessor name.
                pass.setUniform("LegacyTerrainFix", batch.chunkFixUBO());
                pass.setUniform("Sampler0", batch.atlasTexture(), sampler);
                pass.setUniform("Sampler2", client.gameRenderer.lightmap(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR));
                for (var layer : group.layers()) {
                    var draws = batch.drawData().get(layer);
                    if (draws.isEmpty()) continue;
                    var pair = ChunkRenderLayers.PIPELINE_MAP.get(batch.renderTranslucent() ? ChunkSectionLayer.TRANSLUCENT : layer);
                    pass.setPipeline(RenderSystem.getCompiledPipeline(batch.renderCollidingBlocks() ? pair.getRight() : pair.getLeft()));
                    pass.drawMultipleIndexed(layer == ChunkSectionLayer.TRANSLUCENT ? draws.reversed() : draws,
                            indexBuffer, indices.type(), List.of("DynamicTransforms"), batch.dynamicTransforms());
                    SchematicAdapter.drawn();
                    SchematicAdapter.frameIndices += draws.stream().mapToLong(draw -> draw.indexCount()).sum();
                }
            }
        } catch (RuntimeException error) {
            SchematicAdapter.failed(error);
        } finally {
            ImmediateState.bypass = bypass;
            ImmediateState.isRenderingLevel = level;
        }
    }
}
