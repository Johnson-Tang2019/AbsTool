package com.abyssredemption.abstool.mixin;

import com.abyssredemption.abstool.client.boat.BoatAssist;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MultiPlayerGameMode.class)
public abstract class BoatAssistContainerInputMixin {
    @Inject(method = "handleContainerInput", at = @At("RETURN"))
    private void abstool$updateDispenser(int id, int slot, int button, ContainerInput input, Player player, CallbackInfo ci) {
        BoatAssist.manualContentsChanged(id);
    }
}
