# Changelog

## [0.2.2+mc26.1.2] - 2026-11-26

### Added
- Formal Gradle + Fabric Loom (`1.19.4`) build system targeting Minecraft `26.1.2` and Java `25`.
- GitHub Actions CI workflow (`.github/workflows/build.yml`) with automatic JAR artifact builds and tag-based releases.
- Custom mod icon (`assets/vmc_dh_compat/icon.png`).
- Mixins for Distant Horizons depth compositing:
  - `BlazeDhRenderApiDefinitionMixin`
  - `RenderUtilMixin`
  - `BlazeDhMetaRendererMixin`
  - `BlazeVanillaFadeRendererMixin`
- `VulkanDhCompositor` Vulkan synchronization, depth-only `VkImageView` management, and depth-aware composite pass.

### Fixed
- Eliminated LOD depth bleed-through, Z-fighting in nearby terrain seams, and top/bottom screen-edge texture corruption under `VulkanMod 0.6.8+26.1.2` + `Distant Horizons 3.3.3-26.1.2`.
- Corrected Vulkan `[0, 1]` NDC depth range reporting and DH projection matrix `zZeroToOne` flag.
- Corrected SSAO normal reconstruction under VulkanMod's negative viewport height.
- Cleaned up CFR decompiler artifacts across original compatibility and Beryl integration classes for reproducible compilation.

## [0.2.1] - Upstream
- Base release by Phatdog731 for Minecraft `26.1.2`.
