# Crimson Horizons

Depth-fixed compatibility bridge between **VulkanMod** and **Distant Horizons** (+ optional **Beryl** shaders) for **Minecraft 26.1.2 (Fabric)**.

Maintained at [`kernelpanic31/crimson-horizons`](https://github.com/kernelpanic31/crimson-horizons), this fork builds upon the original `vmc-dh-compat` by **Phatdog731** and incorporates architectural depth-compositing fixes inspired by **Braffolk** (`Braffolk/distant-horizons-vulkanmod`) to eliminate LOD depth bleed-through, Z-fighting, screen-edge artifacts, and SSAO normal inversion under VulkanMod `0.6.8+26.1.2`.

---

## Requirements

| Mod / Runtime | Tested Version |
| :--- | :--- |
| **Minecraft** | `26.1.2` |
| **Java** | `25` |
| **Fabric Loader** | `0.20.1+` |
| **VulkanMod** | `0.6.8+26.1.2` |
| **Distant Horizons** | `3.3.3-26.1.2` |
| **Beryl** *(optional)* | `0.2.1-alpha` |

---

## What Was Fixed (`0.2.2+mc26.1.2`)

1. **Vulkan `[0, 1]` Depth Range Alignment (`BlazeDhRenderApiDefinitionMixin`, `RenderUtilMixin`)**
   - Aligned `getDepthRange()` with `VkGpuDevice.isZZeroToOne()` (`ZERO_TO_ONE` instead of `NEG_ONE_TO_POS_ONE`).
   - Updated DH projection matrix construction (`zZeroToOne = true`) so DH LOD depth values match VulkanMod's depth buffer conventions.
2. **Depth-Aware LOD Copy Pass (`BlazeDhMetaRendererMixin`, `VulkanDhCompositor`)**
   - Enabled depth writes and `LESS_OR_EQUAL` depth testing during the DH-to-Minecraft composite copy pass (`DhCopy`).
   - Added fragment shader `discard` when `dhDepth >= 1.0` (sky pixels) and wrote `gl_FragDepth = dhDepth` so near vanilla geometry cleanly occludes LODs without Z-fighting.
3. **Vulkan-Safe Vanilla Fade Sampling (`BlazeVanillaFadeRendererMixin`, `VulkanDhCompositor`)**
   - Replaced unsafe live `MainTarget` sampling with explicit Vulkan image layout transitions (`COLOR_ATTACHMENT_OPTIMAL` / `DEPTH_STENCIL_ATTACHMENT_OPTIMAL` -> `SHADER_READ_ONLY_OPTIMAL`), dedicated depth-only `VkImageView` creation/caching, and safe blit/copy fallbacks.
4. **Flipped-Viewport SSAO Fix (`DhShaderFixer`)**
   - Fixed inverted screen-space derivative normals (`cross(dFdy(...), dFdx(...))`) under VulkanMod's negative viewport Y convention, alongside GLSL-to-SPIR-V patches (`sampler2DShadow` `clamp()` guards, `mat3`/`mat4` array indexing, and `gl_VertexID`).

---

## Building from Source

```bash
# Linux / macOS
./gradlew build

# Windows (PowerShell)
.\gradlew.bat build
```

The compiled mod JAR is output to `build/libs/crimson-horizons-<version>.jar`.

---

## Credits & License

- **Original mod (`vmc-dh-compat`):** **Phatdog731**
- **Depth-compositing reference (`distant-horizons-vulkanmod`):** **Braffolk**
- **Crimson Horizons (`26.1.2` Depth-Fix Fork):** **kernelpanic31**

Licensed under the [MIT License](LICENSE).
