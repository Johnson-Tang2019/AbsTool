package com.abyssredemption.abstool.fabric.compat.schematic;

import java.util.Map;
import java.util.Set;

/** Version gate for Minecraft 26.4.1; optional renderer bytecode is checked separately. */
public final class SchematicVersions {
    public static final Set<String> REQUIRED = Set.of("minecraft", "litematica", "malilib", "iris", "sodium");
    public static final Map<String, String> BASELINE = Map.of(
            "minecraft", "26.4.1",
            "litematica", "0.30.2",
            "malilib", "0.31.1",
            "iris", "1.12.5+mc26.4.1",
            "sodium", "0.9.4+mc26.4");

    private SchematicVersions() {}

    public static String rejection(Map<String, String> installed, boolean physicalClient) {
        if (!physicalClient) return "Physical server";
        for (String id : REQUIRED.stream().sorted().toList()) {
            if (installed.get(id) == null) return "Missing " + id;
        }
        if (!"26.4.1".equals(installed.get("minecraft"))) return "Unsupported minecraft " + installed.get("minecraft");
        for (String id : Set.of("iris", "sodium")) {
            // Sodium's 26.4.x release uses the base game suffix on patch releases.
            if (id.equals("sodium") && installed.get(id).endsWith("+mc26.4")) continue;
            if (!installed.get(id).endsWith("+mc26.4.1")) return "Unsupported " + id + " " + installed.get(id);
        }
        return "";
    }
}
