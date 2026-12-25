## 0.6.0-beta.2 for Minecraft 26.4.1

- Bring the 26.4 feature set to Fabric and NeoForge for Minecraft 26.4.1. Update checks now select builds for the exact game version and loader.
- Load settings and vault records from 26.4, falling back to 26.3 when the configuration directory is shared. New saves use separate 26.4.1 files.
- Retain shared waypoints, server statistics and spreadsheet exports, tracking, automatic boat refills, mob grouping, clipboard screenshots, camera and flight controls, and block replacement.
- Start low-ceiling flight on the first airborne input tick using vanilla glide prediction on both loaders.
- Wrap statistics buttons to keep labels readable at narrow window sizes.
- Refresh the optional Fabric integrations for TweakerMore 3.35.0 shulker box hints and Tweakeroo 0.31.2 elytra equipment.
- Update the Fabric OpenGL schematic shader adapter for Litematica 0.30.1 and 0.30.2, MaLiLib 0.31.1, Iris 1.12.5 and Sodium 0.9.4.

Requires Java 25 and Cloth Config 26.4.173 or later. Use Fabric Loader 0.20.1 with Fabric API 0.169.5+26.4.1 or later, or NeoForge 26.4.1.5-beta or later.
