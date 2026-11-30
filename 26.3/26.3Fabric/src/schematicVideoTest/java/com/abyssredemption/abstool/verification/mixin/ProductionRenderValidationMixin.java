package com.abyssredemption.abstool.verification.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.renderpearl.frontend.FrontendGpuDevice;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Use the normal player runtime validation setting in this dev-only footage fixture. */
@Mixin(FrontendGpuDevice.class)
public class ProductionRenderValidationMixin {
    @ModifyExpressionValue(method = "<clinit>", at = @At(value = "FIELD",
            target = "Lnet/minecraft/SharedConstants;IS_RUNNING_IN_IDE:Z", opcode = Opcodes.GETSTATIC))
    private static boolean productionValidation(boolean ide) {
        return false;
    }
}
