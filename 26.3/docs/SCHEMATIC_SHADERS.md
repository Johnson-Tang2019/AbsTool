# Minecraft 26.3 schematic shaders

Open **Ab's Tool → Optimization → Schematic shader compatibility** and select **AUTO**.
This adapter is available on Fabric with Litematica, MaLiLib, Iris and Sodium installed on OpenGL.
Use `/abstool schematicshader status` to check the active state and installed versions.

## 26.3 dependency combinations

| Litematica | MaLiLib | Iris on Fabric | Sodium |
| --- | --- | --- | --- |
| [0.29.0](https://modrinth.com/mod/litematica/version/fEqsesPK) | [0.30.1](https://modrinth.com/mod/malilib/version/DPcJACN6) | [1.11.5](https://modrinth.com/mod/iris/version/2nyTWtzT), [1.11.6](https://modrinth.com/mod/iris/version/bAdKrpw8), [1.11.7](https://modrinth.com/mod/iris/version/vTN4NRGW) | [0.9.2](https://modrinth.com/mod/sodium/version/bAZQdGpg) |
| [0.29.1](https://modrinth.com/mod/litematica/version/ZqV316KY) | [0.30.2](https://modrinth.com/mod/malilib/version/JX9bESec) | [1.11.6](https://modrinth.com/mod/iris/version/bAdKrpw8), [1.11.7](https://modrinth.com/mod/iris/version/vTN4NRGW) | [0.9.2](https://modrinth.com/mod/sodium/version/bAZQdGpg) |

The table follows the published Fabric JAR metadata as of 2026-11-30.
MaLiLib 0.30.0 is below either Litematica release's minimum. MaLiLib 0.30.2 also
requires Litematica 0.29.1 and excludes Iris 1.11.5. Sodium 0.9.3 and 0.9.4-beta.2
declare an incompatibility with the Iris versions in this table.

The 26.3 adapter binds the terrain uniform as `LegacyTerrainFix`, matching both
published Litematica releases. Both ship identical bytecode for the three
schematic target classes, and the MaLiLib pipeline class has the same hash in
0.30.1 and 0.30.2. The adapter checks those resources and Iris's required method
and field signatures before applying its Mixins.

The upstream [Forgematica file list](https://www.curseforge.com/minecraft/mc-mods/forgematica/files/all)
has a NeoForge build for 26.2. The 26.3 footage uses Fabric. Other shader loaders,
render backends, third-party schematic mods, and future releases require separate validation.

## Runtime results

All five rows expanded by Iris version completed an isolated Fabric client run
with Complementary Reimagined r5.6.1 on OpenGL. Each run compared the same
camera before and after enabling the adapter while keeping shaders active.
The latest combination also passed with Photon v1.3b and Bliss v2.1.2.
The video shows the latest combination with Complementary Reimagined, including
the textured translucent pavilion and the real wall in front of the projection.

## Reproduce the footage

In the `26.3` build, put the 26.3 Fabric dependency JARs in
`build/schematic26-audit` as `litematica-0.29.1.jar`, `malilib-0.30.2.jar`,
`iris-1.11.7.jar` and `sodium-0.9.2.jar`. Put the Complementary Reimagined
r5.6.1 pack there as `ComplementaryReimagined.zip`. Run:

```powershell
.\gradlew.bat :fabric:runClientGameTest -PworldTests -PschematicVideoTest -Pvideo
```

Use `-Plitematica=0.29.0 -Pmalilib=0.30.1 -Piris=1.11.5` to select the older
boundary. Omit `-Pvideo` to capture the comparison frames only. The fixture
starts a disposable world and captures the actual render target. The fixture
uses normal player GPU validation settings for the game test since Iris's
center-depth sampler trips MaLiLib's stricter IDE validation. This shim is
part of the test mod only.
