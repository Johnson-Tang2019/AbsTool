package com.abyssredemption.abstool.verification.mixin;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Shader regressions use the same graphics validation setting as release clients. */
@Mixin(Minecraft.class)
public class ProductionGraphicsTestMixin {
    @ModifyArg(method = "<init>", at = @At(value = "INVOKE", target =
            "Lcom/mojang/renderpearl/api/device/GpuDebugOptions;<init>(IZZZZZ)V"), index = 5)
    private boolean useReleaseGraphicsValidation(boolean strict) {
        return strict && !Boolean.getBoolean("abstool.schematicTests") && !Boolean.getBoolean("abstool.schematicVideo");
    }
}
