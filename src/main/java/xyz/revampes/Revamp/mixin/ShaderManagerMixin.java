package xyz.revampes.Revamp.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.renderpearl.api.device.GpuDevice;
import net.minecraft.client.renderer.ShaderManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.revampes.Revamp.Revampes;
import xyz.revampes.Revamp.utility.ShaderPipelines;

/**
 * Compiles the mod's own render pipelines after every shader reload.
 * <p>
 * 26.3 compiles pipelines exclusively from {@code RenderPipelines.requiredPipelines()}
 * and {@code optionalPipelines()} inside {@code ShaderManager}, then installs the
 * resulting {@link PipelineCache} as the one {@code RenderSystem.getCompiledPipeline}
 * reads. Pipelines registered through {@code RenderPipelines.register} from a mod are
 * absent from that cache, so drawing with them threw
 * {@code Failed to find or load pipeline revampes:pipeline/...}.
 * <p>
 * {@code ShaderManager.apply} is where the compiled pipelines are inserted and the
 * finished cache is published, so injecting at its tail runs after the new cache is
 * already current and before the caller ever draws with it.
 */
@Mixin(ShaderManager.class)
public class ShaderManagerMixin {

    @Inject(method = "apply", at = @At("TAIL"))
    private void revampes$compilePipelines(GpuDevice device, ShaderManager.PendingResults results,
            CallbackInfo info, @Local(index = 5) PipelineCache cache) {
        // Compile into the very cache this reload just installed: PipelineCache#get
        // memoizes per cache, so a pipeline compiled against any other cache would
        // still be missing from the one RenderSystem.getCompiledPipeline consults.
        try {
            ShaderPipelines.compile(cache);
        } catch (Exception e) {
            // A broken mod pipeline must never abort the vanilla shader reload.
            Revampes.LOGGER.error("Failed to compile Revampes pipelines", e);
        }
    }
}
