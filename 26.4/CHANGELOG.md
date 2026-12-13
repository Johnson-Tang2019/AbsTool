## 0.6.0-beta.1 for Minecraft 26.4

- Port Ab’s Tool to Minecraft 26.4 on Fabric and NeoForge. Carry over settings and tracked vault records from 26.3 when both versions use the same configuration directory.
- Refill reachable empty dispensers in the background, including dispensers with an exposed side. Skip failed interactions and mark failed targets in red while they are within reach.
- Port settings, shared waypoints, server statistics, overlays, block replacement, and update checks to the 26.4 APIs.
- Adapt the Fabric schematic renderer for Litematica 0.30.0 and Iris 1.12.4 on OpenGL. The Vulkan shader test encountered a GPU device loss, so the schematic shader adapter uses OpenGL in this release.
