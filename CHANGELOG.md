# Changelog

## 0.5.0-beta.18 — 2026-12-04 — Minecraft 26.3

- Refill obstructed dispensers in batches when beta.18 is installed on both the client and server. Include empty dispensers confirmed by Jade within the server's configured query distance. The server validates the target, protection rules, container lock and inventory before adding one boat.
- Continue with the next batch as soon as the server confirms the current one. Newly confirmed empty dispensers can be filled immediately. Servers without the refill protocol keep the existing visible-dispenser behavior.

## 0.5.0-beta.17 — 2026-12-04 — Minecraft 26.3

- Check nearby dispensers concurrently with Jade, reuse known inventory results, and move immediately to the next reachable dispenser after the current one synchronizes.
- Recheck dispensers after activation so an emptied dispenser can receive another boat without waiting for its cached preview to expire. Refills still verify all nine slots and run without showing a dispenser screen.

## 0.5.0-beta.16 — 2026-12-04 — Minecraft 26.3

- Add `/abreplace <from> <to> <old_block> <new_block>` on Fabric and NeoForge. Replace matching blocks in loaded chunks using the server's vanilla `/fill` permission. Preserve every source block-state property and reject incompatible target blocks before sending any edits.
- Apply strict fills to retain stair shapes, slab positions, waterlogging, and other state values. `/abreplace cancel` stops unsent edits. Source blocks that can store block entity data are protected.
- Anchor dispenser, furnace, and vault tracers to the center of the view using the world projection for the current frame.
- Reuse tracked dispenser contents for boat refills and refresh the marker when automatic or manual inventory changes are observed.

## 0.5.0-beta.15 — 2026-11-30 — Minecraft 26.3

- Refill reachable empty dispensers with one boat or raft in the background, without displaying a dispenser screen. Use Jade inventory previews when available and check the synchronized slots before transferring an item.
- Add an independent empty-dispenser tracker under Boat Assist on Fabric and NeoForge. It uses Jade on both sides and shares the furnace tracker’s outlines, tracers, and label settings.

## 0.5.0-beta.14 — 2026-11-30 — Minecraft 26.3

- Add an optional third-person camera pullback while riding a happy ghast on Fabric and NeoForge.
- Set the target distance in Optimization, from 8 to 32 blocks with a default of 16. The camera keeps vanilla wall collision and uses its usual distance after dismounting.

## 0.5.0-beta.13 — 2026-11-30 — Minecraft 26.3

- Add Boat Assist settings on Fabric and NeoForge. The two options are off by default, and sneaking pauses them.
- Use normal attacks to break reachable boats and rafts without passengers, including chest variants.
- Move one boat or raft from the player's inventory into a reachable dispenser after its synchronized menu confirms that all nine slots are empty.

## 0.5.0-beta.12 — 2026-11-30 — Minecraft 26.3

- Fix missing Litematica schematic block textures under Iris on Fabric by binding the terrain uniform used by Minecraft 26.3.
- Verify all five installable combinations of Litematica 0.29.0–0.29.1 and Iris 1.11.5–1.11.7 with Sodium 0.9.2 and Complementary Reimagined. The latest combination also passes with Photon and Bliss. See the [26.3 compatibility matrix](26.3/docs/SCHEMATIC_SHADERS.md).
- Publish the Minecraft 26.3 beta for both Fabric and NeoForge. The schematic shader integration requires Fabric and Iris.

## 0.5.0-beta.11 — 2026-11-18 — Minecraft 26.3

- Export the server overview, daily and weekly trends, and all available leaderboard pages into one Excel workbook.
- Add the Pigeon and Street Wanderer boards when the server supports them, and include their available data in the statistics workbook.
- Add a separate Excel export for synchronized shared waypoints, including coordinates, dimension, category, color, symbol, and server-enabled status. Both exports save to the game instance's `abstool-exports` directory.

## 0.5.0-beta.10 — 2026-11-17 — Minecraft 26.3

- Add automatic Ab's Tool update checks and in-game installation on Fabric and NeoForge.
- Enable beta updates by default and offer a stable-only channel in settings.
- Match the current Minecraft version and loader, verify downloads against the GitHub release checksum, and back up the old JAR before replacement after Minecraft exits.

## 0.5.0-beta.9 — 2026-10-22 — Minecraft 26.3

- Add per-server personal color visibility controls beside the shared-waypoint category headers. Viewers can hide/show colors without mutating server data; keep hidden points available in the settings list.
- Add an opt-in nearly-overlapping mob renderer with stable representatives, strict box/appearance matching, native name/count labels and immediate separation/disable restoration. Preserve entity simulation, collision and server data.
- Share both features and render mixins across Fabric and NeoForge. Add grouping checks and an isolated real-client screenshot fixture with optional installed Iris/Sodium and Complementary shader dependencies.
- Verify both loader builds and shared-code parity. Verify actual Fabric GPU rendering with vanilla and Iris 1.11.7 / Sodium 0.9.2 / Complementary Reimagined 5.6.1, including count labels, separation restoration, color visibility and saved preferences. NeoForge runtime and other shaderpacks are not covered by those captures.

## 0.5.0-beta.8 — 2026-10-19 — Minecraft 26.3

- Add administrator-editable names to waypoint color categories, synchronized through an optional AbsServerTool 0.3.8 channel. Recheck permissions and category revisions before sending changes; viewers can read names and older servers retain their existing waypoint support.
- Replace solid category buttons with low-opacity surfaces and borders. Lighten the in-game Ab's Tool settings backdrop and remove its blur without changing other game menus.
- Prefix server-synchronized Xaero display names with a small server-rack glyph on both loaders. Preserve original names in server records and mutation requests.
- Verify category wire fixtures, permission loss, conflicts, disconnect isolation, glyph resources and shared Fabric/NeoForge implementation during builds.
- 新增管理员可编辑、全服同步的颜色分类名称；分类栏与设置背景改为浅色半透明；服务器同步标点增加简约服务器图标。

## 0.5.0-beta.7 — 2026-10-19 — Minecraft 26.3

- Automatically copy successfully saved screenshots as image data to the system clipboard on both loaders. Keep vanilla PNG saves, prepare PNG/BMP formats off-thread, and publish through Minecraft's SDL clipboard API on its main thread. Add an enabled-by-default toggle and localized success/failure messages.
- Show all synchronized server waypoints directly below the shared-waypoint settings status. Group by color with individual collapse controls, expand/collapse all, live counts, and refresh.
- Add a shared details/editor screen for names, dimension IDs, coordinates, symbols, colors, and visibility. Viewers receive read-only fields; live permission loss, changed revisions, disabled synchronization, and disconnected sessions prevent writes.
- Extend dual-loader bytecode parity and automated checks to the clipboard hook and waypoint browser. Verify image decoding/orientation, actual screenshot save-call targets, grouping updates, and viewer/admin write gates on both loaders.
- 双端新增截图自动复制图片到剪贴板、按颜色分组且可折叠的共享标点列表，以及管理员编辑／普通玩家只读的详情界面。

## 0.5.0-beta.6 — 2026-10-13 — Minecraft 26.3

- Add NeoForge Xaero shared waypoint display, waypoint-list management buttons, edit screen, and World Map right-click publish/update/delete actions with the same server permission and synchronization gates as Fabric.
- Move the Xaero bridge, screens, menu actions, mixin, and interface checks to shared 26.3 code. Keep only loader resource discovery and screen event registration in the platform adapters; there is no Xaero version ceiling on either loader.
- Verify current Fabric (4 Minimap / 4 World Map) and NeoForge (3 Minimap / 3 World Map) release JAR interfaces. Add NeoForge server-format packet checks and a build gate comparing shared Xaero bytecode and mixin configuration across both release JARs.
- 补齐 NeoForge 的 Xaero 共享标点及右键菜单功能；两端共用核心实现，构建和发布时检查公共代码一致性。

## 0.5.0-beta.5 — 2026-10-13 — Minecraft 26.3

- Replace the Xaero World Map 1.46.4 whitelist with bytecode interface checks. Verify Minecraft 26.3 Minimap 26.5.1–26.6.0 and World Map 1.46.2–1.47.0 release JARs; later compatible interfaces are accepted without a version ceiling.
- Register Ab's Tool keys in vanilla Controls on Fabric and NeoForge. Settings default to R+B with two rebindable keys; unbinding either key enables a single-key shortcut, and unbinding both disables it.
- Make the dedicated low-ceiling elytra launch key unbound by default and configure it through vanilla Controls. The configured trigger mode still controls whether the dedicated key or sneak+jump activates the feature.
- 取消 Xaero 世界地图的固定版本限制，新增原版按键绑定设置：默认 R+B 打开设置，起飞快捷键默认不绑定。

## 0.5.0-beta.4 — 2026-10-13 — Minecraft 26.3

- Add optional Fabric Xaero World Map right-click actions to publish local waypoints and update or delete server-shared waypoints. Enable writes only after server capability, permission, and snapshot checks.
- Align both loader clients with AbsServerTool 0.3.6 shared waypoint packets, including combined mutation requests, fixed-width colors, nullable delta bodies, dataset revisions, and error messages.
- Verify independent server-format packet fixtures and keep the optional Xaero menu smoke fixtures out of production JARs. NeoForge receives the packet changes; the Xaero GUI bridge is Fabric-only.
- 新增 Fabric 版 Xaero 世界地图右键共享标点操作，并同步双加载器客户端的服务器共享标点协议。

## 0.5.0-beta.3 — 2026-10-12 — Minecraft 26.3

- Detect the Xaero waypoint interface at runtime instead of requiring one Minimap version. Verified the contract against Fabric releases 26.5.1, 26.5.2, 26.5.3, and 26.6.0 for Minecraft 26.3; disable the bridge if a later release changes the required interface.
- Fix the Iris and Sodium version identifiers to match their actual mod metadata. Support Iris 1.11.5–1.11.7, Litematica 0.29.0–0.29.1, and MaLiLib 0.30.0–0.30.2 on Minecraft 26.3 when the required bytecode contract matches. Later Iris 26.3 releases can pass the same structural check automatically.
- 扩展 26.3 Fabric 版 Xaero 与 Iris 兼容范围；后续版本通过接口检查时自动启用，接口不符时安全停用相关功能。

## 0.5.0-beta.2 — 2026-10-03 — Minecraft 26.3

- Accept Fabric API 0.160.6+26.3 and Cloth Config 26.3.158, matching installed Minecraft 26.3 client versions. Compile both loaders against these minimum dependencies.
- 兼容 Fabric API 0.160.6+26.3 与 Cloth Config 26.3.158，修复已有客户端因依赖版本门槛过高而无法启动的问题。

## 0.5.0-beta.1 — 2026-10-03 — Minecraft 26.3

- Add a separate Minecraft 26.3 Gradle project for Fabric and NeoForge. Keep the Minecraft 26.2 source tree, dependencies, wrapper, release tags, and build tasks intact.
- Include the client performance profiler and its server statistics display in both 26.3 loader builds.
- Update the 26.3 client to the new input and rendering APIs, and pin optional Litematica, MaLiLib, Iris, Sodium, TweakerMore, and Tweakeroo integrations to their 26.3 builds.
- Store 26.3 settings and vault data in version-specific files so neither game version overwrites the other's local configuration.
- 发布 Minecraft 26.3 的独立测试版构建；26.2 源码、构建环境与原有发布标签继续保留。

## 0.4.12 — 2026-09-30

- Add an optional client protocol for server-owned Xaero waypoints, including authoritative snapshots, ordered deltas, revision conflict handling, and session cleanup.
- Integrate Fabric with Xaero's Minimap 26.5.0 through a dedicated third-party waypoint collection. Administrators can publish local waypoints and submit server waypoint edits or removals from the Xaero list.
- Add bilingual R+B settings and status information. Keep unknown Xaero versions disabled; NeoForge includes the optional protocol but has no Xaero display integration yet.
- The companion AbsServerTool server capability is not implemented in this release. Shared waypoints remain unavailable until a matching server version is installed.
- 新增客户端共享标点协议与 Fabric 版 Xaero 26.5.0 兼容入口；管理员可在 Xaero 列表中发布、编辑和删除服务器标点。
- 需要后续服务端 AbsServerTool 实现对应能力，当前版本不会在旧服务端启用共享标点。

## 0.4.11 — 2026-09-29

- Show AbsServerTool's completed advancement leaderboard in Server Stats on Fabric and NeoForge. Each row displays the number of completed, visible advancements returned by the server.
- Keep protocol v2; request the new leaderboard only when the server advertises its advancement capability. Older servers show an unsupported metric message.
- 在服务器统计中增加“进度”排行，显示每位玩家已完成的可显示进度数；旧服务器会提示不支持该统计项目。

## 0.4.10 — 2026-09-29

- Lower the Minecraft 26.2 Fabric Loader requirement from 0.19.5 to 0.19.3. Fabric API accepts 0.19.3, and the Mixin Extras annotations used by Ab's Tool are present in the version bundled with that loader.
- Build both loader variants against their declared dependencies. In-game behavior on Fabric Loader 0.19.3 has not been tested.
- 兼容 Minecraft 26.2 的 Fabric Loader 0.19.3，修复启动时 Ab's Tool 的版本依赖冲突。

## 0.4.9 — 2026-09-20

- Add the missing Fabric statistics transport and share statistics models, codecs and UI across both loaders.
- Display live statistics directly in the top Server Stats category, preserving Cloth Config navigation without a switch, hidden sentinel or second click.
- Show explicit disconnected, unsupported, protocol mismatch and timeout states; clear cached statistics when connections change.
- 补齐 Fabric 统计通信与页面；点击顶部“服务器统计”直接展示数据，保留导航条，移除隐藏跳转项及二次点击。
- 无接口、未连接、协议不兼容和超时均显示明确状态，切换服务器时清空缓存。

## 0.4.8 — 2026-09-20

- Replace reflection with an explicitly registered NeoForge server-statistics opener.
- Hide the server-statistics category on Fabric, where the NeoForge-only screen is unavailable.
- Verify the full request-to-next-tick opener path and single-shot behavior before release.
- 使用 NeoForge 显式注册的统计页面打开器替代反射；Fabric 不再显示不可用入口，并在发布前验证完整单次调用链。

## 0.4.7 — 2026-09-20

- Queue the top Server Stats category action for the next client tick and hide the intermediate page entry.
- Add automated verification that the navigation request is consumed exactly once.
- 顶部“服务器统计”分类改为下一客户端 tick 打开，并隐藏中间页面内容；新增一次性请求自动验证。

## 0.4.6 — 2026-09-20

- Open the server statistics screen automatically when the top-level Server Stats category is selected; remove the extra page action.
- 选择顶部“服务器统计”分类后自动打开统计界面，移除页面内的二次点击入口。

## 0.4.5 — 2026-09-20

- Replace the server statistics toggle with a direct clickable action in the top-level settings page.
- 将服务器统计开关改为顶部独立页面中的直接点击入口。

## 0.4.4 — 2026-09-20

- Add a dedicated top-level Server Stats settings page while preserving the existing navigation categories.
- 在顶部导航中新增独立的“服务器统计”页面，保留原有导航分类不变。

## 0.4.3 — 2026-09-20

- Open the server statistics screen on the client tick after saving the settings action, so the settings screen cannot override it during close.
- 修复从设置菜单打开服务器统计时被设置界面关闭流程覆盖的问题。

## 0.4.2 — 2026-09-20

- Move the server statistics action to the top of the tracking settings page.
- 将服务器统计入口移动到追踪设置页顶部。

## 0.4.1 — 2026-09-20

- Remove the standalone server statistics keybind; keep `R+B` for the Ab's Tool settings menu.
- Add an "Open Server Stats" action to the mod settings menu.
- 移除服务器统计独立快捷键，保留 `R+B` 打开 Ab's Tool 设置菜单；新增设置菜单中的服务器统计入口。

## 0.4.0 — 2026-09-20

- Add a NeoForge client dashboard for compatible Ab's Server Tool protocol v2
  servers, including overview statistics, play-time, placement and death
  leaderboards, trends, pagination, refresh handling, and availability states.
- Keep the dashboard unavailable when the server component is missing or uses an
  incompatible protocol instead of presenting stale or unsupported data.
- 新增 NeoForge 服务器统计面板，支持总览、在线时间、方块放置、死亡排行与趋势；
  未安装兼容服务端或协议不匹配时会明确提示，不展示无效数据。

## 0.3.0 — 2026-09-15

- Add optional low-ceiling elytra launch on both loaders: equip from normal
  inventory, inject one normal jump edge and request glide once after vanilla
  airborne movement synchronization. Default off; Sneak + Jump or configurable key.
- Delegate equipment to Fabric Tweakeroo 0.29.5 when its auto-switch is enabled;
  otherwise use one bounded inventory swap. Preserve equipment and release
  control for upstream landing behavior. Cancel conflicting or timed-out actions.
- Add Elytra Assist to All / Optimization. No propulsion or automatic item use.
- 新增低顶空鞘翅快速起飞：支持物品栏换装、Tweakeroo 可选共存与独立快捷键。

## 0.2.4 — 2026-09-15

- Add an optional most-common-item icon for mixed shulker boxes in TweakerMore.
  Aggregate quantities across slots, keep deterministic ties, preserve upstream
  name overrides and mixed-box fill-bar behavior. Default on; configurable under
  Quick Settings while the audited renderer is present.
- 用总数量最多的物品图标替换混合潜影盒省略号，可在快捷设置关闭。


## 0.2.3 — 2026-09-15

- Add a conditional Quick Settings category for applicable TweakerMore shulker-box
  settings on Fabric, also shared with All. Hide it when TweakerMore is absent.
- Use original configuration values, defaults, bounds, callbacks and persistence;
  discard edits without changing the optional mod. Keep both loaders independent
  of a required TweakerMore/MaLiLib runtime dependency.
- 新增快捷设置：安装 TweakerMore 时显示其可用潜影盒相关配置，未安装时隐藏。


## 0.2.2 — 2026-09-15

- Expand Fabric schematic shader support to audited Litematica 0.28.3/4/5/6/8
  and MaLiLib 0.29.2–0.29.6, respecting each upstream minimum dependency.
- Add Iris 1.11.1 with Sodium 0.9.0; retain 1.11.2/0.9.1 and 1.11.4/0.9.2.
- Preserve release-class fingerprint checks, including the older Litematica
  sampler implementation; show the actual versions of all four dependencies.
- 新增多个投影／前置版本兼容，按依赖规则开放 51 个组合；不允许任意混搭。
  Iris 1.11.0、未核查版本和被修改的适配目标类仍不启用适配。


## 0.2.1 — 2026-09-14

- Add Fabric projection shader compatibility for Iris 1.11.2+mc26.2 paired with
  Sodium 0.9.1+mc26.2. Keep Iris 1.11.4 / Sodium 0.9.2 support.
- Validate the additional Iris release bytecode and show installed versions in diagnostics.
- 新增 Iris 1.11.2 + Sodium 0.9.1 的投影光影适配，保留原版本组合。
  Litematica 0.28.8 与 MaLiLib 0.29.6 版本要求不变。


## 0.2.0 — 2026-09-14

- Add All / Tracking / Optimization tabs to the existing shared settings screen.
- Add an experimental Fabric Litematica 0.28.8 / MaLiLib 0.29.6 / Iris 1.11.4 /
  Sodium 0.9.2 adapter for Minecraft 26.2 OpenGL. Preserve actual block meshes,
  textures, translucency, upstream placement/layer logic and world depth.
- Add AUTO/OFF, block-mesh opacity, rate-limited diagnostics and a local status command.
- Keep optional rendering Mixins separate from existing network Mixins; gate
  recognized versions and original dependency bytecode before applying hooks.
- Preserve unknown JSON fields and existing config backups without rewriting vault records.
- Add isolated real-world visual fixtures, frame-interval sampling, configuration
  migration checks, dependency-startup checks and dual-loader build CI.
- Verify the pinned combination with Complementary Reimagined r5.9.1 in game;
  retain explicit coverage limits. NeoForge does not enable the new projection adapter.

### 中文

- 统一设置新增“全部／追踪／优化”分类，继续使用 R+B、ModMenu 和 NeoForge 设置入口。
- 新增 Fabric 实验性投影光影适配，已实际检查贴图、透明度、复杂模型、遮挡、
  旋转镜像、切层、第三人称、资源重载、缩放和较大投影；用户已确认显示结果。
- 保留宝库、熔炉、旧配置与记录、网络 Mixin 和双加载器安装包。
- 仅支持文档列出的固定版本组合；NeoForge 暂不支持新增投影适配。
