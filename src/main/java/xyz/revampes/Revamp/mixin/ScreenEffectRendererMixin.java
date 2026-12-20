package xyz.revampes.Revamp.mixin;

import net.minecraft.client.renderer.ScreenEffectRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import xyz.revampes.Revamp.modules.ModuleManager;

@Mixin(ScreenEffectRenderer.class)
public class ScreenEffectRendererMixin {
    @Inject(method = "submitFire", at = @At("HEAD"), cancellable = true)
    private static void onRenderFireOverlay(CallbackInfo ci) {
        if (ModuleManager.noOverlay.isEnabled() && ModuleManager.noOverlay.fire.isToggled())
            ci.cancel();
    }

    @Inject(method = "submitWater", at = @At("HEAD"), cancellable = true)
    private static void renderUnderwaterOverlayHook(CallbackInfo ci) {
        if (ModuleManager.noOverlay.isEnabled() && ModuleManager.noOverlay.water.isToggled())
            ci.cancel();
    }

    @Inject(method = "submitBlockSprite", at = @At("HEAD"), cancellable = true)
    private static void renderInWallOverlayHook(CallbackInfo ci) {
        if (ModuleManager.noOverlay.isEnabled() && ModuleManager.noOverlay.inWall.isToggled())
            ci.cancel();
    }
}