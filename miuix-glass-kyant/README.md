# Miuix glass renderer bridge

Android adaptation of [Miuix v0.9.5-rc07](https://github.com/compose-miuix-ui/miuix/tree/fd21be92e00c385788c02f24e6f3eb75209f5a6f/miuix-glass)
(Apache-2.0). The local adaptation started at `bc8c16f174967aaa6d9824d8aaac34cbfb12c944`.
GlassShader, GlassUniforms and GlassColorBlend use [rc08](https://github.com/compose-miuix-ui/miuix/tree/14a5fe7c8f897f65f3041bc3348b19a1b7fc89cd/miuix-glass)
for the Adreno Vulkan fix (#563). The app excludes the published glass
module and shares the other Miuix modules with this library via `miuixVersion`.

Keep the Android navigation inset implementation in GlassNavigationBar.kt.
The common shader pipeline uses the rc08 blur and material APIs. NovelBook
selects Miuix, Frosted or Kyant in glassImpl and retains per-renderer tuning,
the modal backdrop capture, custom action bar and native Liquid dock. The
Kyant adapter reuses the Miuix recording at full resolution. The rc07 shape
provides the continuous outline to the renderer, replacing the extra mask.
Popup input handling now comes from miuix-ui.

## Native Liquid dock
The Liquid-only portrait dock ports the actual AndroidLiquidGlass 2.0.2 catalog
components `LiquidBottomTabs`, `LiquidBottomTab`, `LiquidButton` and their
`DampedDragAnimation`, `InteractiveHighlight`, `DragGestureInspector`
from commit e09a0cb02de6d566c9de0070fcd3329d759ea005
(https://github.com/Kyant0/AndroidLiquidGlass/tree/e09a0cb02de6d566c9de0070fcd3329d759ea005/app/src/commonMain/kotlin/com/kyant/backdrop/catalog,
Apache-2.0, see LICENSE). Adaptations: use app theme and independent tuning,
guard external page changes/input visibility, keep existing search action and
dock show/hide motion, and supply the existing Miuix backdrop as input.
Landscape retains the existing navigation rail.
