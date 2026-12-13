package com.abyssredemption.abstool.mixin;

import com.abyssredemption.abstool.client.boat.BoatAssist;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public abstract class BoatAssistUseMixin {
    @Inject(method = "startUseItem", at = @At("HEAD"))
    private void abstool$manualUse(CallbackInfo ci) {
        BoatAssist.manualUse((Minecraft) (Object) this);
    }
}
