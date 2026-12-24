# Miuix glass renderer bridge
This Android library includes unmodified Miuix glass component source from tag
v0.9.5-rc06, commit 5c732e1181e5d7d1d19b36fcd1c93fdc6cc5014e, Apache-2.0:
https://github.com/compose-miuix-ui/miuix/tree/v0.9.5-rc06/miuix-glass

The only renderer integration points are Glass.kt's common glassImpl,
KyantGlassRenderer.kt, and ScrimBackdrop.kt's padding support. The Miuix renderer
remains the default, while a composition-scoped renderer selection can use
upstream Kyant0/AndroidLiquidGlass (Backdrop) 2.0.2, Apache-2.0. The source
adapter reuses Miuix captures rather than recording a second full-screen layer.
Miuix component layouts, gestures, animation, theme, popup routing, and their
original fallbacks remain unchanged. Kyant uses full-resolution rendering and
a different refraction/blur recipe, so device validation is required.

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
