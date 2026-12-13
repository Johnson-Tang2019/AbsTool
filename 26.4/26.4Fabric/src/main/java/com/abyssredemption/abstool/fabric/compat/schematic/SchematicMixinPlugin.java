package com.abyssredemption.abstool.fabric.compat.schematic;

import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class SchematicMixinPlugin implements IMixinConfigPlugin {
    private record Target(String mod, String resource, String sha256) {}
    private static final List<Target> TARGETS = List.of(
            new Target("litematica", "fi/dy/masa/litematica/render/schematic/ChunkRenderBatchDrawLegacy.class", "5b9339eb3ffdc0d0a396b8d7bf08fe07826db6bc576397d5e162deec4fc06f36"),
            new Target("litematica", "fi/dy/masa/litematica/render/schematic/ChunkRenderBatchDrawSimple.class", "064f723576d64a5c409da623d10f48ed79b2ea4fed503d2db98b7310c539af10"),
            new Target("litematica", "fi/dy/masa/litematica/render/schematic/cache/BufferBuilderCache.class", "777c8e958b957f0645f064c5bda9fd6dcbdd6bfb42d30c36ae3e6a5959e8852b"),
            new Target("litematica", "fi/dy/masa/litematica/render/schematic/WorldRendererSchematic.class", "4770b8696e02e989a90527be46e761000a562211832c1827a2cdf3f009e16ac7"));
    public static boolean supported;
    public static String reason = "Not initialized";
    public void onLoad(String mixinPackage) {
        supported = false;
        var loader = FabricLoader.getInstance();
        var installed = new java.util.HashMap<String, String>();
        SchematicVersions.REQUIRED.forEach(id -> loader.getModContainer(id).ifPresent(
                mod -> installed.put(id, mod.getMetadata().getVersion().getFriendlyString())));
        reason = SchematicVersions.rejection(installed, loader.getEnvironmentType() == EnvType.CLIENT);
        if (!reason.isEmpty()) return;
        // Hash original class resources, never load optional targets at discovery time.
        // This also rejects modified binaries reusing a recognized version string.
        try {
            var digest = java.security.MessageDigest.getInstance("SHA-256");
            for (var target : TARGETS) {
                var path = loader.getModContainer(target.mod()).orElseThrow().findPath(target.resource()).orElseThrow();
                String actual = java.util.HexFormat.of().formatHex(digest.digest(java.nio.file.Files.readAllBytes(path)));
                if (!actual.equals(target.sha256())) { reason = "Unsupported bytecode: " + target.resource(); return; }
            }
            var iris = loader.getModContainer("iris").orElseThrow();
            reason = IrisBytecodeContract.rejection(resource ->
                    java.nio.file.Files.readAllBytes(iris.findPath(resource).orElseThrow()));
            if (!reason.isEmpty()) return;
            supported = true;
            reason = "Supported Minecraft 26.4 dependency contract";
        } catch (IOException | java.security.NoSuchAlgorithmException | java.util.NoSuchElementException | IllegalArgumentException e) {
            reason = "Cannot inspect optional dependency: " + e.getMessage();
        }
    }
    public boolean shouldApplyMixin(String target, String mixin) { return supported; }
    public String getRefMapperConfig() { return null; }
    public void acceptTargets(Set<String> mine, Set<String> others) {}
    public List<String> getMixins() { return null; }
    public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
