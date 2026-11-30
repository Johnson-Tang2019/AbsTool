package com.abyssredemption.abstool.mixin;

import com.abyssredemption.abstool.client.vault.config.ConfigManager;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(Camera.class)
public abstract class HappyGhastCameraMixin {
    @Shadow public abstract Entity entity();

    @ModifyArg(method = "alignWithEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"), index = 0)
    private float abstool$happyGhastDistance(float distance) {
        var config = ConfigManager.get();
        var player = Minecraft.getInstance().player;
        if (config.happyGhastCamera && player != null && entity() == player && player.getVehicle() instanceof HappyGhast) {
            return Math.max(distance, config.happyGhastCameraDistance);
        }
        return distance;
    }
}
