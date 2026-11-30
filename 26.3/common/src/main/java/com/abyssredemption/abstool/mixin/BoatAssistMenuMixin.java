package com.abyssredemption.abstool.mixin;

import com.abyssredemption.abstool.client.boat.BoatAssist;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class BoatAssistMenuMixin {
    @Inject(method = "handleOpenScreen", at = @At("RETURN"))
    private void abstool$opened(ClientboundOpenScreenPacket packet, CallbackInfo ci) {
        BoatAssist.opened();
    }

    @Inject(method = "handleContainerContent", at = @At("RETURN"))
    private void abstool$contents(ClientboundContainerSetContentPacket packet, CallbackInfo ci) {
        BoatAssist.receivedContents(packet.containerId());
    }
}
