package xyz.revampes.Revamp.commands.impl;

import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import xyz.revampes.Revamp.commands.Command;
import xyz.revampes.Revamp.commands.CommandManager;
import xyz.revampes.Revamp.gui.ClickGui;
import xyz.revampes.Revamp.modules.ModuleManager;
import xyz.revampes.Revamp.modules.impl.client.UI;
import xyz.revampes.Revamp.utility.Utils;

import static xyz.revampes.Revamp.Revampes.mc;

public class MenuCommand extends Command {
    public MenuCommand() {
        super("revampes", "Opens the Revampes mod menu", "menu");
    }

    /**
     * Unlike every other client command, the menu is also reachable as {@code /revampes}: it is
     * the one command a user is likely to try the vanilla way first, and Hypixel has no
     * {@code /revampes} to collide with.
     */
    @Override
    public boolean allowsSlashPrefix() {
        return true;
    }

    /**
     * Also reachable while the {@code Commands} module is off. The menu is the only way to switch
     * that module back on, so gating the menu behind it would make the toggle a one-way trip:
     * turning Commands off would leave the client unreachable and unrecoverable from chat.
     */
    @Override
    public boolean runsWithCommandsDisabled() {
        return true;
    }

    @Override
    public void execute(String[] args) {
        // No nullCheck() here: the command hook (ConnectionMixin) already only fires while
        // connected, and bailing out early would make the command silently do nothing.
        UI ui = ModuleManager.ui;
        if (ui == null) {
            sendError("UI module is not registered");
            return;
        }

        if (mc.gui.screen() instanceof ClickGui) {
            // Already the menu: fall through and re-assert a fresh one, so a stale instance can
            // never leave the command answering "already open" while drawing nothing.
            ui.openMenu();
            Utils.addChatMessage("§eRefreshed the Revampes mod menu");
            return;
        }

        // Typing the command necessarily leaves the ChatScreen open, so the menu must be allowed
        // to replace it -- otherwise the command only ever printed "close your screen first".
        // Real gameplay screens (container, pause menu, ...) are still respected.
        if (mc.gui.screen() != null && !canReplaceScreen(mc.gui.screen())) {
            sendError("Close your current screen first, then run " + CommandManager.PREFIX + "revampes");
            return;
        }

        // The ClickGui is driven by the UI module: UI.onEnable() opens the screen and
        // UI.onDisable() closes it. Enable it first so the module stays in sync (otherwise
        // UI.onUpdate() would immediately disable it), then (re)assert the screen through
        // openMenu(), which also stamps the open tick and therefore covers the case where the
        // module was already enabled and enable() early-returned.
        if (!ui.isEnabled()) {
            ui.enable();
        }
        ui.openMenu();
        Utils.addChatMessage("§aOpened the Revampes mod menu");
    }

    /**
     * Whether the menu may take over the given screen. Chat is always replaceable (that is where
     * the command is typed from); containers and menus are not, so the player does not lose
     * their open chest or settings page.
     */
    private static boolean canReplaceScreen(Screen screen) {
        return screen instanceof ChatScreen;
    }
}
