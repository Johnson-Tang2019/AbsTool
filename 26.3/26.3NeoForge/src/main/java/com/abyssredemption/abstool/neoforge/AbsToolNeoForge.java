package com.abyssredemption.abstool.neoforge;

import com.abyssredemption.abstool.AbsTool;
import com.abyssredemption.abstool.boat.BoatRefillPayload;
import com.abyssredemption.abstool.boat.BoatRefillServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.TriState;
import net.minecraft.world.InteractionHand;
import net.neoforged.fml.common.Mod;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

@Mod(AbsTool.MOD_ID)
public final class AbsToolNeoForge {
    public AbsToolNeoForge(IEventBus modEventBus) {
        AbsTool.init();
        modEventBus.addListener(this::registerRefill);
    }

    private void registerRefill(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1").optional();
        registrar.playToServer(BoatRefillPayload.Request.TYPE, BoatRefillPayload.Request.CODEC, (request, context) -> {
            if (context.player() instanceof ServerPlayer player && player.connection.hasChannel(BoatRefillPayload.Result.TYPE.id())) {
                context.reply(BoatRefillServer.refill(player, request, (source, hit) -> {
                    var interaction = NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(
                            source, InteractionHand.MAIN_HAND, hit.getBlockPos(), hit));
                    return !interaction.isCanceled() && interaction.getUseBlock() != TriState.FALSE;
                }));
            }
        });
        registrar.playToClient(BoatRefillPayload.Result.TYPE, BoatRefillPayload.Result.CODEC);
    }
}
