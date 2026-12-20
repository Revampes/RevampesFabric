# Revampes — Minecraft 26.2 → 26.3 migration

Status: **in progress**. Branch `26.3`.

## Version bump applied

`gradle.properties`:

```properties
minecraft_version=26.3
loader_version=0.20.1
loom_version=1.17-SNAPSHOT
mod_version=1.3.10+26.3
fabric_api_version=0.170.0+26.3
```

`0.170.0+26.3` is the newest Fabric API build for 26.3 (see
`https://maven.fabricmc.net/net/fabricmc/fabric-api/fabric-api/maven-metadata.xml`).
It pulls `fabric-rendering-v1:27.3.5`, which is already `renderpearl`-aware —
an older `25.1.6` entry in the Gradle cache is stale and unused.

`build.gradle` gained `-Xmaxerrs 10000` on `JavaCompile` so a single compile
run reports every break instead of the first 100.

## Tooling (`tools/`)

| script | purpose | output |
| --- | --- | --- |
| `parse-errors.ps1` | reconstruct javac errors from a gradle log | `build-26.3-errors.txt` |
| `diff-jars.ps1` | diff the 26.2 / 26.3 deobf jars | `outer-removed.txt`, `outer-added.txt`, `moves.txt` |
| `used-imports.ps1` | intersect `moves.txt` with imports used by the mod | `used-moves.txt` |
| `used-removed.ps1` | intersect `outer-removed.txt` with imports used by the mod | `used-removed.txt`, `missing-imports.txt` |

Class indexes of the two deobf jars live in `mc262-index.txt` / `mc263-index.txt`.

Baseline first-pass numbers: **534 raw javac errors → 260 parsed**.
Jar diff: **271 removed / 517 added / 136 moved** top-level classes; 19 moves and
24 removals touch code this mod imports.

## `com.mojang.blaze3d` → `com.mojang.renderpearl`

26.3 introduced a new graphics abstraction, `renderpearl`, and moved the GPU
classes out of `blaze3d`. Full rename list used by this mod:

| 26.2 | 26.3 |
| --- | --- |
| `com.mojang.blaze3d.buffers.GpuBuffer` | `com.mojang.renderpearl.api.buffers.GpuBuffer` |
| `com.mojang.blaze3d.buffers.GpuBufferSlice` | `com.mojang.renderpearl.api.buffers.GpuBufferSlice` |
| `com.mojang.blaze3d.GpuFormat` | `com.mojang.renderpearl.api.GpuFormat` |
| `com.mojang.blaze3d.IndexType` | `com.mojang.renderpearl.api.pipeline.IndexType` |
| `com.mojang.blaze3d.pipeline.BindGroupLayout` | `com.mojang.renderpearl.api.pipeline.BindGroupLayout` |
| `com.mojang.blaze3d.pipeline.BlendFunction` | `com.mojang.renderpearl.api.pipeline.BlendFunction` |
| `com.mojang.blaze3d.pipeline.ColorTargetState` | `com.mojang.renderpearl.api.pipeline.ColorTargetState` |
| `com.mojang.blaze3d.pipeline.DepthStencilState` | `com.mojang.renderpearl.api.pipeline.DepthStencilState` |
| `com.mojang.blaze3d.pipeline.RenderPipeline` | `com.mojang.renderpearl.api.pipeline.RenderPipeline` |
| `com.mojang.blaze3d.platform.CompareOp` | `com.mojang.renderpearl.api.pipeline.CompareOp` |
| `com.mojang.blaze3d.PrimitiveTopology` | `com.mojang.renderpearl.api.pipeline.PrimitiveTopology` |
| `com.mojang.blaze3d.shaders.UniformType` | `com.mojang.renderpearl.api.pipeline.UniformType` |
| `com.mojang.blaze3d.systems.CommandEncoder` | `com.mojang.renderpearl.api.commands.CommandEncoder` |
| `com.mojang.blaze3d.systems.RenderPass` | `com.mojang.renderpearl.api.commands.RenderPass` |
| `com.mojang.blaze3d.textures.FilterMode` | `com.mojang.renderpearl.api.textures.FilterMode` |
| `com.mojang.blaze3d.textures.GpuSampler` | `com.mojang.renderpearl.api.textures.GpuSampler` |
| `com.mojang.blaze3d.textures.GpuTexture` | `com.mojang.renderpearl.api.textures.GpuTexture` |
| `com.mojang.blaze3d.textures.GpuTextureView` | `com.mojang.renderpearl.api.textures.GpuTextureView` |

`RenderSystem.getDevice()` now returns `renderpearl.api.device.GpuDevice`.
The instance API is unchanged (`createBuffer`, `createTexture`,
`createTextureView`, `createCommandEncoder`), as is `CommandEncoder` and
`RenderPass`, so only imports/type names had to change for those call sites.

`com.mojang.blaze3d.pipeline.*` still exists but now only holds
`MainTarget`, `RenderTarget`, `TextureTarget` and `PipelineCache`.

## Pipeline registration is gone — `RenderPipelines` is closed

* `RenderPipelines.register(...)` is now `private`.
* `RenderPipelines.LINES_SNIPPET` / `DEBUG_FILLED_SNIPPET` / `GUI_TEXTURED_SNIPPET`
  are now `private` static fields (still present).
* `RenderPipelines` only exposes `requiredPipelines()` / `optionalPipelines()`.
* The `GUI` pipeline no longer exists; the nearest equivalents are
  `GUI_TEXTURED` and `GUI_OPAQUE_TEXTURED_BACKGROUND`.

Consequence: `ShaderPipelines` (custom `DEPTH_TEST_LINES`, `ESP_LINES`,
`QUADS`, `ESP_QUADS`, `WORLD_TRIANGLES`, `ENTITY_TRANSLUCENT_NO_DEPTH`) cannot
be registered the 26.2 way any more.

**Chosen approach:** widen the private bits through
`src/main/resources/revampes.accesswidener`:

```
accessible method net/minecraft/client/renderer/RenderPipelines register (Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;)Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;
accessible field net/minecraft/client/renderer/RenderPipelines LINES_SNIPPET Lcom/mojang/renderpearl/api/pipeline/RenderPipeline$Snippet;
accessible field net/minecraft/client/renderer/RenderPipelines DEBUG_FILLED_SNIPPET Lcom/mojang/renderpearl/api/pipeline/RenderPipeline$Snippet;
accessible field net/minecraft/client/renderer/RenderPipelines GUI_TEXTURED_SNIPPET Lcom/mojang/renderpearl/api/pipeline/RenderPipeline$Snippet;
```

Alternative (larger refactor, not done): declare the pipelines in
`assets/revampes/pipelines/*.json` and index them via a resource-pack manifest,
then look them up by `Identifier`. Preferred if the access widener ever stops
working, but it also requires shipping the vertex/fragment shaders as data.

## Minecraft class renames / removals

| 26.2 | 26.3 |
| --- | --- |
| `net.minecraft.world.entity.monster.EnderMan` | `net.minecraft.world.entity.monster.Enderman` |
| `net.minecraft.network.protocol.game.ServerboundSwingPacket` | `net.minecraft.network.protocol.game.ServerboundPunchPacket` |
| `net.minecraft.client.renderer.RenderLayer` | `net.minecraft.client.renderer.rendertype.RenderType` |
| `net.minecraft.client.renderer.ItemInHandRenderer` | `net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer` |
| `net.minecraft.client.renderer.rendertype.OutputTarget` | *removed* — `RenderSetup` now takes the target inline |
| `net.minecraft.world.item.AxeItem` | *removed* — axes are data-driven |
| `net.minecraft.world.item.HoeItem` | *removed* — hoes are data-driven |
| `net.minecraft.world.item.ShovelItem` | *removed* — shovels are data-driven |
| `Items.DYED_TERRACOTTA` | per-colour `*_TERRACOTTA` entries |
| `Items.STAINED_GLASS` | per-colour `*_STAINED_GLASS` entries |

`RenderTypes.lines()`, `.debugQuads()`, `.debugFilledBox()` and the
`RenderTypes.LINES*` constants cover the vanilla default render types.

## Input: GLFW → SDL3

26.3 ships `org.lwjgl.sdl` (LWJGL 3.4.3) and dropped `org.lwjgl.glfw`.
`com.mojang.blaze3d.platform.InputConstants` is the supported polling API:

```java
InputConstants.isKeyDown(int keyCode)              // boolean, was isKeyDown(Window, int)
InputConstants.KEY_LCONTROL / KEY_RCONTROL / ...   // replaces GLFW_KEY_*
InputConstants.PRESS / RELEASE / REPEAT            // replaces GLFW_PRESS / GLFW_RELEASE
InputConstants.MOD_SHIFT / MOD_CONTROL / MOD_ALT / MOD_SUPER
InputConstants.MOUSE_BUTTON_LEFT / _MIDDLE / _RIGHT / _4 .. _8
InputConstants.UNKNOWN                             // replaces GLFW_KEY_UNKNOWN
```

* `InputConstants.Key.Type` only has `KEYBOARD` and `MOUSE` now — the
  `KEYSYM` / `SCANCODE` cases in `KeyMappingMixin` must collapse into one
  `KEYBOARD` branch.
* `InputConstants.grabMouse(Window, double, double)` and
  `InputConstants.releaseMouse(Window, double, double)` replace
  `glfwSetInputMode(GLFW_CURSOR, ...)` + `glfwSetCursorPos` for `UngrabMouse`.
* `MouseHandler.isLeftPressed()` / `isMiddlePressed()` / `isRightPressed()`
  replace `glfwGetMouseButton(...) == GLFW_PRESS` for the three standard buttons.
* `MouseHandler` gained `grabMouse()` / `releaseMouse()` / `isMouseGrabbed()`.

## Other API changes

* `RenderSystem` kept `getDevice()`, `getSequentialBuffer()`,
  `bindDefaultUniforms(RenderPass)`, `getSamplerCache()`.
* `RenderPipeline` getters are now `List`-returning:
  `getColorTargetStates()` and `getVertexFormatBindings()` return
  `List<...>`, not arrays — indexing works, `length` must become `size()`.
* `InputConstants.isKeyDown` signature change (see above), 4 call sites.
* `mulPose(Quaternionf)` overload removed from the class that matrix-multiplied
  in place — 8 call sites need `mul(Quaternionf)` or an explicit `Matrix4f`.

## Remaining work

1. **Access widener + `ShaderPipelines`** — add the 4 lines above, then swap
   `RenderPipelines.register` → widened `register`, restore the snippet fields.
2. **`RenderLayers`** — drop `OutputTarget`; verify `RenderSetup` still has
   `setLayeringTransform` / `withTexture` / `useLightmap` / `useOverlay` /
   `sortOnUpload`.
3. **`RenderUtils`** — import moves only; `RenderPipelines.GUI` → `GUI_TEXTURED`.
4. **Input layer** — `Input`, `KeyMappingMixin`, `KeyboardHandlerMixin`,
   `MouseHandlerMixin`, `KeyAction`, `Module`, `UngrabMouse`,
   `ScrollableTooltips`, `BetterTerminal`, `LeapMenuRenderer`,
   `CroesusKeyMappings`, `FreeLook`.
5. **Item classes** — `AxeItem` / `HoeItem` / `ShovelItem` call sites in items
   and mixins; move behaviour onto components / tags.
6. **`ItemInHandRenderer`** — migrate to `FirstPersonHandsAndItemsRenderer`.
7. **Entity rename** — `EnderMan` → `Enderman` everywhere, including
   `revampes.mixins.json` targets.
8. **Packet rename** — `ServerboundSwingPacket` → `ServerboundPunchPacket`.
9. **Render-graph call sites** — `GlassRenderer`, `DungeonMapRenderer`,
   `PearlImpactProjector`, `KuudraRenderUtil`, `HudMixin`,
   `LevelRendererMixin`, `GameRendererMixin`, `LightmapMixin`.
10. **Re-verify every entry in `revampes.mixins.json`** (50+ targets) against
    `mc263-index.txt`; bump `compatibilityLevel` only if Java changes.
11. Loop `./gradlew build -x test` until green.
