package com.abyssredemption.abstool.client.boat;

import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

/** Reads the standard Jade item preview. The synced menu is authoritative for transfers. */
public final class JadeDispenser {
    private static final Identifier DEFAULT_STORAGE = Identifier.parse("minecraft:item_storage.default");

    public enum Contents { UNKNOWN, EMPTY, OCCUPIED, UNAVAILABLE }

    private JadeDispenser() {}

    public static BlockPos position(CompoundTag tag) {
        var x = tag.getInt("x");
        var y = tag.getInt("y");
        var z = tag.getInt("z");
        return x.isPresent() && y.isPresent() && z.isPresent() ? new BlockPos(x.get(), y.get(), z.get()) : null;
    }

    public static Contents read(ClientLevel level, CompoundTag tag) {
        var block = tag.getString("BlockId");
        if (block.isEmpty()) return Contents.UNKNOWN;
        if (!block.get().equals("minecraft:dispenser")) return Contents.UNAVAILABLE;
        if (tag.getBooleanOr("Locked", false) || tag.getBooleanOr("Loot", false)) return Contents.UNAVAILABLE;
        if (!(tag.get("minecraft:item_storage") instanceof ByteArrayTag data)) return Contents.UNKNOWN;
        var buffer = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(data.getAsByteArray()), level.registryAccess());
        try {
            Class<?> groupType = Class.forName("snownee.jade.api.view.ViewGroup");
            // Jade's count-preserving item wrapper uses the vanilla optional stack wire format.
            @SuppressWarnings("unchecked")
            var codec = (StreamCodec<RegistryFriendlyByteBuf, ?>) groupType.getMethod("listCodec", StreamCodec.class)
                    .invoke(null, ItemStack.OPTIONAL_STREAM_CODEC);
            if (!(codec.decode(buffer) instanceof Map.Entry<?, ?> storage) || buffer.isReadable()
                    || !(storage.getValue() instanceof List<?> groups) || groups.isEmpty()) return Contents.UNKNOWN;
            var viewsField = groupType.getField("views");
            var extraData = groupType.getMethod("getExtraData");
            boolean collecting = false;
            for (Object group : groups) {
                if (!(viewsField.get(group) instanceof List<?> views)) return Contents.UNKNOWN;
                if (views.stream().anyMatch(view -> view instanceof ItemStack stack && !stack.isEmpty())) {
                    return Contents.OCCUPIED;
                }
                if (extraData.invoke(group) instanceof CompoundTag details) {
                    collecting |= details.getFloatOr("Collecting", 1F) < 1F;
                }
            }
            return !collecting && DEFAULT_STORAGE.equals(storage.getKey()) ? Contents.EMPTY : Contents.UNKNOWN;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            return Contents.UNKNOWN;
        } finally {
            buffer.release();
        }
    }
}
