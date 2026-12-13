package com.abyssredemption.abstool.client.furnace;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.IdMapper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Optional Jade adapter. Its own handshake supplies the provider ID mapping. */
public final class JadeBridge {
    public static final String TRACKER_REQUEST = "abstool_request";
    public static final String BOAT_REQUEST = "abstool_boat_request";
    private static final String STORAGE_PROVIDER = "snownee.jade.addon.universal.ItemStorageProvider";
    private static boolean missing;
    private JadeBridge() {}

    public static boolean request(BlockPos pos, long token) {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return false;
        double range = client.player.blockInteractionRange() + FurnaceTracker.config().jadeExtraRange;
        if (pos.distSqr(client.player.blockPosition()) > range * range) return false;
        return request(client, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false),
                TRACKER_REQUEST, token, "snownee.jade.addon.vanilla.FurnaceProvider", "INSTANCE");
    }

    public static boolean requestDispenser(BlockHitResult hit, String key, long token) {
        return request(Minecraft.getInstance(), hit, key, token, STORAGE_PROVIDER, "BLOCK");
    }

    private static boolean request(Minecraft client, BlockHitResult hit, String key, long token,
                                   String providerClass, String providerField) {
        if (missing || client.player == null || client.getConnection() == null) return false;
        try {
            Class<?> center = Class.forName("snownee.jade.impl.ObjectDataCenter");
            if (!center.getField("serverConnected").getBoolean(null)) return false;
            Object provider = Class.forName(providerClass).getField(providerField).get(null);
            Class<?> registration = Class.forName("snownee.jade.impl.WailaCommonRegistration");
            Object lookup = registration.getField("blockDataProviders").get(registration.getMethod("instance").invoke(null));
            if (!(lookup.getClass().getMethod("idMapper").invoke(lookup) instanceof IdMapper<?> mapper)
                    || !isMapped(mapper, provider)) return false;
            Class<?> sync = Class.forName("snownee.jade.impl.BlockAccessorImpl$SyncData");
            CompoundTag extra = new CompoundTag();
            extra.putLong(key, token);
            Object data = sync.getConstructor(boolean.class, BlockHitResult.class, ItemStack.class, CompoundTag.class)
                    .newInstance(false, hit, ItemStack.EMPTY, extra);
            CustomPacketPayload packet = (CustomPacketPayload) Class.forName("snownee.jade.network.RequestBlockPacket")
                    .getConstructor(sync, List.class).newInstance(data, List.of(provider));
            client.getConnection().send(new ServerboundCustomPayloadPacket(packet));
            return true;
        } catch (ClassNotFoundException e) {
            if ("snownee.jade.impl.ObjectDataCenter".equals(e.getMessage())) missing = true;
            return false;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    private static boolean isMapped(IdMapper<?> mapper, Object provider) {
        return ((IdMapper<Object>) mapper).getId(provider) >= 0;
    }
}
