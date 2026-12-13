package com.abyssredemption.abstool.fabric;

import com.abyssredemption.abstool.boat.BoatRefillPayload;
import com.abyssredemption.abstool.boat.BoatRefillServer;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;

final class BoatRefillNetworking {
    private BoatRefillNetworking() {}

    static void register() {
        PayloadTypeRegistry.serverboundPlay().register(BoatRefillPayload.Request.TYPE, BoatRefillPayload.Request.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(BoatRefillPayload.Result.TYPE, BoatRefillPayload.Result.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(BoatRefillPayload.Request.TYPE, (request, context) -> {
            var player = context.player();
            if (ServerPlayNetworking.canSend(player, BoatRefillPayload.Result.TYPE)) {
                var result = BoatRefillServer.refill(player, request, (source, hit) ->
                        UseBlockCallback.EVENT.invoker().interact(source, source.level(), InteractionHand.MAIN_HAND, hit)
                                == InteractionResult.PASS);
                context.responseSender().sendPacket(result);
            }
        });
    }
}
