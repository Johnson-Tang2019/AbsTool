package com.abyssredemption.abstool.mixin;

import com.abyssredemption.abstool.client.boat.BoatAssist;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import net.minecraft.world.level.block.LevelEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class BoatAssistMenuMixin {
    @Inject(method = "handleOpenScreen", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/gui/screens/MenuScreens;create(Lnet/minecraft/world/inventory/MenuType;Lnet/minecraft/client/Minecraft;ILnet/minecraft/network/chat/Component;)V"), cancellable = true)
    private void abstool$backgroundMenu(ClientboundOpenScreenPacket packet, CallbackInfo ci) {
        if (BoatAssist.openInBackground(packet.getType(), packet.getContainerId())) ci.cancel();
    }

    @Inject(method = "handleOpenScreen", at = @At("RETURN"))
    private void abstool$opened(ClientboundOpenScreenPacket packet, CallbackInfo ci) {
        BoatAssist.opened();
    }

    @Inject(method = "handleContainerContent", at = @At("RETURN"))
    private void abstool$contents(ClientboundContainerSetContentPacket packet, CallbackInfo ci) {
        BoatAssist.receivedContents(packet.containerId());
    }

    @Inject(method = "handleContainerSetSlot", at = @At("RETURN"))
    private void abstool$slot(ClientboundContainerSetSlotPacket packet, CallbackInfo ci) {
        if (packet.getSlot() >= 0 && packet.getSlot() < 9) BoatAssist.manualContentsChanged(packet.getContainerId());
    }

    @Inject(method = "handleLevelEvent", at = @At("RETURN"))
    private void abstool$dispenserFired(ClientboundLevelEventPacket packet, CallbackInfo ci) {
        int event = packet.getType();
        if (event == LevelEvent.SOUND_DISPENSER_DISPENSE || event == LevelEvent.SOUND_DISPENSER_FAIL
                || event == LevelEvent.SOUND_DISPENSER_PROJECTILE_LAUNCH) {
            BoatAssist.dispenserFired(packet.getPos());
        }
    }
}
