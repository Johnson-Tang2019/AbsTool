package com.abyssredemption.abstool.fabric.compat.schematic.mixin;

import com.abyssredemption.abstool.fabric.compat.schematic.SchematicAdapter;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexFormat;
import fi.dy.masa.litematica.render.schematic.buffers.BufferBuilderSchematic;
import net.irisshaders.iris.vertices.ImmediateState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "fi.dy.masa.litematica.render.schematic.cache.BufferBuilderCache", remap = false)
public class SchematicBuffersMixin {
    @WrapOperation(method = "lambda$getBuilder$0", at = @At(value = "NEW", target = "fi/dy/masa/litematica/render/schematic/buffers/BufferBuilderSchematic"))
    private static BufferBuilderSchematic stableFormat(ByteBufferBuilder allocator, PrimitiveTopology topology, VertexFormat format, Operation<BufferBuilderSchematic> original) {
        if (!SchematicAdapter.active()) return original.call(allocator, topology, format);
        boolean previous = ImmediateState.skipExtension.get();
        ImmediateState.skipExtension.set(true);
        try { return original.call(allocator, topology, format); }
        finally { ImmediateState.skipExtension.set(previous); }
    }
}
