package xyz.revampes.Revamp.modules.impl.client;

import xyz.revampes.Revamp.commands.CommandManager;
import xyz.revampes.Revamp.modules.Module;

public class Commands extends Module {
    public Commands() {
        super("Commands", "指令", category.Client);

        // The chat-command hook (ConnectionMixin) is gated on this module being enabled, so shipping
        // it disabled made ";help" and "/revampes" silently fall through to the server -- the menu
        // was unreachable from chat on a fresh config. Enable it out of the box;
        // ConfigManager.enableDefaultModules() applies this to configs that have no saved entry for
        // the module, and the user can still switch it off from the menu.
        //
        // Switching it off now disables the ";" command layer only: MenuCommand opts out via
        // Command#runsWithCommandsDisabled(), so /revampes keeps working and the menu -- the only
        // way to turn this module back on -- stays reachable.
        this.defaultEnabled = true;
    }

    @Override
    public String getDesc() {
        if (UI.lang.getValue() == 1) {
            return "客户端指令 (" + CommandManager.PREFIX + "help)，菜单 ("
                    + CommandManager.PREFIX + "revampes 或 " + CommandManager.SLASH_PREFIX + "revampes)";
        }
        return "Client commands (" + CommandManager.PREFIX + "help), menu ("
                + CommandManager.PREFIX + "revampes or " + CommandManager.SLASH_PREFIX + "revampes)";
    }
}