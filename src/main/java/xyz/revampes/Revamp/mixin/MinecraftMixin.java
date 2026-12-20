package xyz.revampes.Revamp.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import xyz.revampes.Revamp.Revampes;
import xyz.revampes.Revamp.config.ConfigManager;
import xyz.revampes.Revamp.events.impl.PostUpdateEvent;
import xyz.revampes.Revamp.events.impl.PreUpdateEvent;
import xyz.revampes.Revamp.gui.LanguageSelectScreen;
import xyz.revampes.Revamp.modules.ModuleManager;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {

    @Shadow
    public ClientLevel level;

    @Shadow
    public LocalPlayer player;

    @Unique
    private boolean revampes$languagePromptShown;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void onInit(CallbackInfo info) {
        ConfigManager.loadConfig();
        ConfigManager.loadServerConfig();
    }

    @Inject(method = "createTitle", at = @At("RETURN"), cancellable = true)
    private void onGetWindowTitle(CallbackInfoReturnable<String> cir) {
        if (ModuleManager.title.isEnabled()) {
            String original = ModuleManager.title.keepOriginal.isToggled() ? cir.getReturnValue() + " " : "";
            cir.setReturnValue(original + "Revampes");
        }
    }
    @Inject(at = @At("HEAD"), method = "tick()V")
    public void onPreTick(CallbackInfo info) {
        // Installs a menu screen that was requested from a chat command on a previous tick.
        // Must run before the rest of the tick: the ChatScreen that requested it has already
        // torn down by now, and doing it here means the screen is live for the whole tick.
        if (xyz.revampes.Revamp.modules.ModuleManager.ui != null) {
            xyz.revampes.Revamp.modules.ModuleManager.ui.tick();
        }
        // Vanilla key mapping for the menu, polled at the same point and for the same reason: the
        // handler has already consumed this tick's key presses, so a mapping assigned in vanilla
        // options can only be read here, never from a client key event.
        xyz.revampes.Revamp.utility.MenuKeyMapping.tick();
        if (level != null && player != null) {
            Revampes.EVENT_BUS.post(new PreUpdateEvent());
        }
    }

    @Inject(at = @At("TAIL"), method = "tick()V")
    public void onPostTick(CallbackInfo info) {
        Minecraft minecraft = (Minecraft) (Object) this;
        if (!revampes$languagePromptShown
                && ConfigManager.shouldShowLanguagePrompt()
                && minecraft.gui.screen() instanceof TitleScreen titleScreen) {
            revampes$languagePromptShown = true;
            minecraft.gui.setScreen(new LanguageSelectScreen(titleScreen));
            return;
        }

        if (level != null && player != null) {
            Revampes.EVENT_BUS.post(new PostUpdateEvent());
        }
    }
}
