# Local mob merging and waypoint visibility

Available in 0.6.0-beta.2 for Minecraft 26.4.1, on Fabric and NeoForge.

## Controls

- Open settings with the configured R+B shortcut. In **Server Shared Waypoints**, each color header has **Hide color / Show color**. All players can use it. This hides that color from their own Xaero Minimap and World Map, while preserving the list, server data and other players' views. The preference is saved separately for each server or singleplayer world.
- In **Optimization**, enable **Merge nearly overlapping mobs**. It defaults to off. Matching mobs whose interpolated collision boxes overlap by at least 98% share one representative model, with a native name tag such as `Cow x 16`. Turning it off restores normal rendering on the next frame.

## Boundaries

This only changes client rendering. It does not remove entities, change collisions, AI, hit targets, server ticks, or multiplayer data. Different entity types, synchronized appearance states, equipment, poses, teams and hurt states stay separate. Players, invisible/glowing mobs, riders, vehicles, leashed mobs and dying mobs are excluded. Grouping is rebuilt during each world extraction, using the same per-entity partial tick as vanilla, including frozen entities. Fixed representatives prevent a chain of nearby mobs from merging a whole crowd.

The render submission stage only consumes extracted scalar flags. Models and count labels use Minecraft's existing entity and text rendering pipelines. No shaderpack or Iris version ceiling is added. Counts use native depth-tested labels within the normal local label distance; the optimization currently considers mobs within 128 blocks of the player.

## Local verification

The Fabric real-client fixture creates a disposable local test world. It checks overlapping groups, restoring a separated mob, disabling grouping, per-color Xaero visibility, and preference reload.

Both loader builds run the overlap-rule verification and compare the shared production code and mixin registrations. NeoForge build parity is separate from the Fabric in-game screenshots.

```powershell
./gradlew.bat :fabric:runClientGameTest -PworldTests -PmobMergeTest
./gradlew.bat :fabric:runClientGameTest -PworldTests -PmobMergeTest -PwithIrisTest
./gradlew.bat build
```

The optional fixture dependencies live under the ignored `build/reference/testmods` directory and never ship in the mod JARs. Runtime evidence and unedited screenshots are preserved under `build/render-preview`.
