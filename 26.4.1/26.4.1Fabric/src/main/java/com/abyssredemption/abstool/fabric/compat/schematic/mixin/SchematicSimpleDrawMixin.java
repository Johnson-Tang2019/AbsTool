package com.abyssredemption.abstool.fabric.compat.schematic.mixin;

import com.abyssredemption.abstool.client.vault.config.ConfigManager;
import com.abyssredemption.abstool.fabric.compat.schematic.SchematicAdapter;
import com.abyssredemption.abstool.fabric.compat.schematic.SchematicPass;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.renderpearl.api.commands.RenderPass;
import fi.dy.masa.litematica.render.IWorldSchematicRenderer;
import fi.dy.masa.litematica.render.schematic.ChunkRenderBatchDrawSimple;
import net.irisshaders.iris.api.v0.IrisApi;
import net.minecraft.client.renderer.chunk.ChunkSectionLayerGroup;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ChunkRenderBatchDrawSimple.class)
public class SchematicSimpleDrawMixin {
    @WrapMethod(method = "drainQueue")
    private void drawAfterIris(IWorldSchematicRenderer renderer, RenderTarget target, ChunkSectionLayerGroup group,
                               Operation<Void> original) {
        if (!SchematicAdapter.active()) {
            original.call(renderer, target, group);
        } else if (!IrisApi.getInstance().isRenderingShadowPass()) {
            SchematicAdapter.enqueue(group, SchematicPass.capture(() -> original.call(renderer, target, group)));
        }
    }

    @ModifyArg(method = "drawEntryInternal", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/DynamicGpuData;writeTransform(Lorg/joml/Matrix4f;Lorg/joml/Vector4f;Lorg/joml/Vector3f;Lorg/joml/Matrix4f;)Lcom/mojang/renderpearl/api/buffers/GpuBufferSlice;"), index = 1)
    private Vector4f multiplyOpacity(Vector4f color) {
        if (SchematicAdapter.active()) color.w *= (float) ConfigManager.get().schematicShaderCompat.opacityMultiplier;
        return color;
    }

    @WrapOperation(method = "drawEntryInternal", at = @At(value = "INVOKE", target =
            "Lcom/mojang/renderpearl/api/commands/RenderPass;drawIndexed(IIIII)V"))
    private void countIndices(RenderPass pass, int indexCount, int instanceCount, int firstIndex, int baseVertex,
                              int firstInstance, Operation<Void> original) {
        original.call(pass, indexCount, instanceCount, firstIndex, baseVertex, firstInstance);
        if (SchematicAdapter.active()) SchematicAdapter.frameIndices += indexCount;
    }
}
