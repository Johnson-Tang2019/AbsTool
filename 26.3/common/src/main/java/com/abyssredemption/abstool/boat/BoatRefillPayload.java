package com.abyssredemption.abstool.boat;

import com.abyssredemption.abstool.AbsTool;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class BoatRefillPayload {
    public static final int MAX_TARGETS = 64;
    public static final int MAX_RADIUS = 6;
    private static final StreamCodec<ByteBuf, List<BlockPos>> POSITIONS =
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_TARGETS));

    private BoatRefillPayload() {}

    public record Request(long id, Identifier dimension, List<BlockPos> positions) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(Identifier.fromNamespaceAndPath(AbsTool.MOD_ID, "boat_refill_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Request::id, Identifier.STREAM_CODEC, Request::dimension,
                POSITIONS, Request::positions, Request::new);

        @Override public Type<Request> type() { return TYPE; }
    }

    public record Result(long id, List<BlockPos> occupied, List<BlockPos> unavailable) implements CustomPacketPayload {
        public static final Type<Result> TYPE = new Type<>(Identifier.fromNamespaceAndPath(AbsTool.MOD_ID, "boat_refill_result"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Result> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Result::id, POSITIONS, Result::occupied,
                POSITIONS, Result::unavailable, Result::new);

        @Override public Type<Result> type() { return TYPE; }
    }
}
