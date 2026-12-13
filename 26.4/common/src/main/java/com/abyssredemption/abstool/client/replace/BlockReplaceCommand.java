package com.abyssredemption.abstool.client.replace;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.commands.arguments.coordinates.Coordinates;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Plans state-exact vanilla fills in the current client world. */
public final class BlockReplaceCommand {
    // A 32³ tile fits the default server limit for one /fill.
    private static final int TILE_SIZE = 32;
    private static final int SEND_INTERVAL = 4;
    private static final SimpleCommandExceptionType UNAVAILABLE = error("unavailable");
    private static final SimpleCommandExceptionType BUSY = error("busy");
    private static final SimpleCommandExceptionType SAME_BLOCK = error("same_block");
    private static final SimpleCommandExceptionType BLOCK_ENTITY = error("block_entity");
    private static final DynamicCommandExceptionType UNKNOWN_BLOCK =
            new DynamicCommandExceptionType(id -> text("unknown_block", id));
    private static final DynamicCommandExceptionType UNSUPPORTED_STATE =
            new DynamicCommandExceptionType(property -> text("unsupported_state", property));
    private static Job job;

    private BlockReplaceCommand() {}

    public static <S> LiteralArgumentBuilder<S> command() {
        return LiteralArgumentBuilder.<S>literal("abreplace")
                .then(RequiredArgumentBuilder.<S, Coordinates>argument("from", BlockPosArgument.blockPos())
                        .then(RequiredArgumentBuilder.<S, Coordinates>argument("to", BlockPosArgument.blockPos())
                                .then(BlockReplaceCommand.<S>blockArgument("old_block")
                                        .then(BlockReplaceCommand.<S>blockArgument("new_block")
                                                .executes(BlockReplaceCommand::start)))))
                .then(LiteralArgumentBuilder.<S>literal("cancel").executes(context -> {
                    if (job == null) return 0;
                    report(Minecraft.getInstance(), "stopped", job.sent);
                    job = null;
                    return 1;
                }));
    }

    private static <S> RequiredArgumentBuilder<S, Identifier> blockArgument(String name) {
        return RequiredArgumentBuilder.<S, Identifier>argument(name, IdentifierArgument.id())
                .suggests((context, builder) -> SuggestionContext.suggestResource(BuiltInRegistries.BLOCK.keySet(), builder));
    }

    private static int start(CommandContext<?> context) throws CommandSyntaxException {
        Minecraft client = Minecraft.getInstance();
        var player = client.player;
        var level = client.level;
        var connection = client.getConnection();
        if (player == null || level == null || !canFill(connection)) throw UNAVAILABLE.create();
        if (job != null) throw BUSY.create();
        var origin = new CommandSourceStack(CommandSource.NULL, player.position(), player.getRotationVector(),
                null, player.permissions(), null, player);
        BlockPos from = context.getArgument("from", Coordinates.class).getBlockPos(origin);
        BlockPos to = context.getArgument("to", Coordinates.class).getBlockPos(origin);
        if (!level.isInWorldBounds(from) || !level.isInWorldBounds(to)) throw BlockPosArgument.ERROR_OUT_OF_WORLD.create();
        BoundingBox bounds = BoundingBox.fromCorners(from, to);
        if (!loaded(level, bounds)) throw BlockPosArgument.ERROR_NOT_LOADED.create();
        Block oldBlock = block(context.getArgument("old_block", Identifier.class));
        Block newBlock = block(context.getArgument("new_block", Identifier.class));
        if (oldBlock == newBlock) throw SAME_BLOCK.create();
        job = new Job(level, connection, bounds, variants(oldBlock, newBlock));
        report(client, "started");
        return 1;
    }

    private static Block block(Identifier id) throws CommandSyntaxException {
        return BuiltInRegistries.BLOCK.getOptional(id).orElseThrow(() -> UNKNOWN_BLOCK.create(id));
    }

    private record Variant(String source, String destination) {}

    private static Map<BlockState, Variant> variants(Block oldBlock, Block newBlock) throws CommandSyntaxException {
        Map<BlockState, Variant> variants = new LinkedHashMap<>();
        for (BlockState source : oldBlock.getStateDefinition().getPossibleStates()) {
            if (source.hasBlockEntity()) throw BLOCK_ENTITY.create();
            BlockState destination = newBlock.defaultBlockState();
            for (Property<?> property : source.getProperties()) {
                Property<?> targetProperty = newBlock.getStateDefinition().getProperty(property.getName());
                destination = transfer(source, destination, property, targetProperty);
            }
            variants.put(source, new Variant(BlockStateParser.serialize(source), BlockStateParser.serialize(destination)));
        }
        return variants;
    }

    private static <S extends Comparable<S>, T extends Comparable<T>> BlockState transfer(
            BlockState source, BlockState destination, Property<S> from, Property<T> to) throws CommandSyntaxException {
        String value = from.getName(source.getValue(from));
        if (to == null) throw UNSUPPORTED_STATE.create(from.getName() + "=" + value);
        var parsed = to.getValue(value);
        if (parsed.isEmpty()) throw UNSUPPORTED_STATE.create(from.getName() + "=" + value);
        return destination.setValue(to, parsed.get());
    }

    public static void tick(Minecraft client) {
        if (job == null) return;
        if (client.level != job.level || client.getConnection() != job.connection || !canFill(job.connection)) {
            report(client, "stopped", job.sent);
            job = null;
            return;
        }
        if (job.delay > 0) {
            job.delay--;
            return;
        }
        if (job.fills.isEmpty()) {
            if (job.next == null) {
                if (job.sent == 0) report(client, "no_matches");
                else report(client, "sent", job.sent);
                job = null;
                return;
            }
            job.tile = job.nextTile();
            if (!loaded(job.level, job.tile)) {
                report(client, "unloaded", job.sent);
                job = null;
                return;
            }
            job.scan();
        }
        if (!job.fills.isEmpty()) {
            if (!loaded(job.level, job.tile)) {
                report(client, "unloaded", job.sent);
                job = null;
                return;
            }
            job.connection.sendCommand(job.fills.removeFirst());
            job.sent++;
            job.delay = SEND_INTERVAL - 1;
        }
    }

    private static boolean canFill(ClientPacketListener connection) {
        if (connection == null) return false;
        var command = connection.commandSuggestions().parse("fill", connection.getSuggestionsProvider());
        return command.parseResults().getContext().getNodes().stream()
                .anyMatch(node -> node.getNode().getName().equals("fill"));
    }

    private static boolean loaded(ClientLevel level, BoundingBox box) {
        for (int x = box.minX() >> 4; x <= box.maxX() >> 4; x++) {
            for (int z = box.minZ() >> 4; z <= box.maxZ() >> 4; z++) {
                if (!level.getChunkSource().hasChunk(x, z)) return false;
            }
        }
        return true;
    }

    private static final class Job {
        final ClientLevel level;
        final ClientPacketListener connection;
        final BoundingBox bounds;
        final Map<BlockState, Variant> variants;
        final ArrayDeque<String> fills = new ArrayDeque<>();
        BlockPos next;
        BoundingBox tile;
        int delay;
        long sent;

        Job(ClientLevel level, ClientPacketListener connection, BoundingBox bounds, Map<BlockState, Variant> variants) {
            this.level = level;
            this.connection = connection;
            this.bounds = bounds;
            this.variants = variants;
            next = new BlockPos(bounds.minX(), bounds.minY(), bounds.minZ());
        }

        BoundingBox nextTile() {
            int x = next.getX(), y = next.getY(), z = next.getZ();
            int maxX = Math.min(x + TILE_SIZE - 1, bounds.maxX());
            int maxY = Math.min(y + TILE_SIZE - 1, bounds.maxY());
            int maxZ = Math.min(z + TILE_SIZE - 1, bounds.maxZ());
            if (maxX < bounds.maxX()) next = new BlockPos(maxX + 1, y, z);
            else if (maxZ < bounds.maxZ()) next = new BlockPos(bounds.minX(), y, maxZ + 1);
            else if (maxY < bounds.maxY()) next = new BlockPos(bounds.minX(), maxY + 1, bounds.minZ());
            else next = null;
            return new BoundingBox(x, y, z, maxX, maxY, maxZ);
        }

        void scan() {
            Map<Variant, BoundingBox> matches = new LinkedHashMap<>();
            for (BlockPos pos : BlockPos.betweenClosed(tile.minX(), tile.minY(), tile.minZ(),
                    tile.maxX(), tile.maxY(), tile.maxZ())) {
                Variant variant = variants.get(level.getBlockState(pos));
                if (variant == null) continue;
                BoundingBox match = matches.get(variant);
                if (match == null) matches.put(variant, new BoundingBox(pos));
                else match.encapsulate(pos);
            }
            for (var match : matches.entrySet()) {
                BoundingBox box = match.getValue();
                Variant variant = match.getKey();
                fills.add("fill %d %d %d %d %d %d %s replace %s strict".formatted(
                        box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ(),
                        variant.destination(), variant.source()));
            }
        }
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("text.abstool.replace." + key, args);
    }

    private static SimpleCommandExceptionType error(String key) {
        return new SimpleCommandExceptionType(text(key));
    }

    private static void report(Minecraft client, String key, Object... args) {
        if (client.player != null) client.player.sendSystemMessage(text(key, args));
    }
}
