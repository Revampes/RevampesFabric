package xyz.revampes.Revamp.modules.impl.client;

import com.mojang.blaze3d.platform.InputConstants;
import xyz.revampes.Revamp.gui.ClickGui;
import xyz.revampes.Revamp.modules.Module;
import xyz.revampes.Revamp.settings.impl.ButtonSetting;
import xyz.revampes.Revamp.settings.impl.SelectSetting;
import xyz.revampes.Revamp.utility.Utils;

public class UI extends Module {

    private String[] langs = new String[]{"English", "简体中文"};
    private String[] clickGuiColors = new String[] {"Light", "Dark"};
    private String[] CNclickGuiColors = new String[] {"浅色", "深色"};

    public static ButtonSetting liquidGlass;
    public static SelectSetting lang, clickGuiColor;

    public UI() {
        // 26.3: keys are SDL scancodes (InputConstants#isKeyDown indexes SDL's keyboard state
        // buffer by scancode). Left and right Shift are distinct, both reachable scancodes --
        // KEY_LSHIFT is 225 and KEY_RSHIFT is 229 -- and either can be bound and detected.
        // The menu defaults to LSHIFT so that the familiar "Shift opens the menu" behaviour holds
        // regardless of which Shift the user concentrates on. Configs written by pre-26.3 builds
        // stored GLFW key codes instead, and those are converted on load by Input.legacyBind.
        super("ClickGui","用户界面", category.Client, InputConstants.KEY_RSHIFT);

        this.registerSetting(lang = new SelectSetting("Language", "语言", 0, langs, langs));
        this.registerSetting(clickGuiColor = new SelectSetting("Background Color", "背景颜色", 1, clickGuiColors, CNclickGuiColors));
        this.registerSetting(liquidGlass = new ButtonSetting("Liquid Glass", "液态玻璃", true));
    }

    @Override
    public String getDesc() {
        if (UI.lang.getValue() == 1) {
            return "这个模块包含全局设置";
        }
        return "This module is a global setting";
    }

    /** Tick the menu screen was opened on; guards against being closed on that same tick. */
    private long openedTick = -1;

    /**
     * Set by {@link #openMenu()} when a screen is requested, consumed by {@link #tick()}.
     *
     * <p>The menu is normally requested from a chat command, so at request time the
     * {@code ChatScreen} is still the active screen and still has to tear itself down: its
     * {@code removed()}/{@code onClose()} path calls {@code setScreen(null)} afterwards, which
     * wiped the {@code ClickGui} that had just been installed. The module then stayed enabled
     * while the screen slot was null -- "opened" but drawing nothing. Deferring the swap to the
     * next client tick is the reliable point: chat teardown is complete, yet no real screen can
     * have taken the slot in between.
     */
    private boolean pendingOpen;

    public void onEnable() {
        openMenu();
    }

    /**
     * Requests the menu screen. Safe to call while the module is already enabled:
     * {@link #enable()} early-returns in that case, which previously left a stale screen in the
     * slot and made the menu unreachable.
     */
    public void openMenu() {
        if (!Utils.nullCheck()) {
            return;
        }
        // Deferred: see pendingOpen. Installing the screen synchronously here is undone by the
        // ChatScreen that is still closing around the command that requested it.
        pendingOpen = true;
    }

    /**
     * Installs a deferred menu screen. Called at the head of every client tick, which is after
     * the previous chat screen has finished tearing down.
     */
    public void tick() {
        if (!pendingOpen) {
            return;
        }
        pendingOpen = false;
        if (!Utils.nullCheck()) {
            return;
        }
        mc.gui.setScreen(new ClickGui());
        openedTick = mc.level == null ? -1 : mc.level.getGameTime();
    }

    public void onDisable() {
        if (!Utils.nullCheck()) {
            return;
        }
        pendingOpen = false;
        openedTick = -1;
        if (mc.gui.screen() instanceof ClickGui) {
            mc.gui.setScreen(null);
        }
    }

    @Override
    public void onUpdate() {
        // A requested-but-not-yet-installed screen is not "closed": the ChatScreen that the
        // command was typed into is still tearing itself down, so any screen check here would
        // disable the module before tick() ever installs the menu.
        if (pendingOpen) {
            return;
        }
        // Never close the menu on the tick it was opened: the open happens inside the same
        // per-tick update sweep, so a screen check here can observe a half-applied state and
        // immediately disable the module again (menu flashes for one frame, or never appears).
        if (mc.level != null && openedTick >= 0 && mc.level.getGameTime() <= openedTick) {
            return;
        }
        // Only close the menu when it is actually still open. A null/other screen means the
        // player left the menu, so disabling is correct.
        if (mc.gui.screen() != null && !(mc.gui.screen() instanceof ClickGui)) {
            this.disable();
        }
    }
}
