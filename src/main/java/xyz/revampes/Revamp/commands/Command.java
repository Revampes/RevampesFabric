package xyz.revampes.Revamp.commands;

import net.minecraft.network.chat.Component;
import xyz.revampes.Revamp.Revampes;
import xyz.revampes.Revamp.utility.Utils;

import java.util.ArrayList;
import java.util.List;

public abstract class Command {
    private final String name;
    private final String alias;
    private final String description;

    public Command(String name, String description, String alias) {
        this.name = name;
        this.description = description;
        this.alias = alias;
    }

    public abstract void execute(String[] args);

    public String getName() {
        return name;
    }

    public String getAliases() {
        return alias;
    }

    public String getDescription() {
        return description;
    }

    /**
     * Whether this command may also be invoked with the vanilla {@code /} prefix instead of the
     * client's {@link CommandManager#PREFIX}.
     *
     * <p>Defaults to {@code false} so {@code ;} stays the only trigger for command names that
     * could collide with real server commands. Commands that opt in are still reachable with
     * {@code ;} as well; see {@link xyz.revampes.Revamp.mixin.ConnectionMixin}.
     */
    public boolean allowsSlashPrefix() {
        return false;
    }

    /**
     * Whether this command still runs when the {@code Commands} module is switched off.
     *
     * <p>{@code Commands} exists to stop the client from touching chat; it is a toggle for the
     * {@code ;} command layer, not a lock on the client itself. A command that is the only way to
     * reach a part of the client has to survive that toggle, or switching the module off strands
     * the user with no way back in except editing the config by hand. Such commands opt in here.
     */
    public boolean runsWithCommandsDisabled() {
        return false;
    }

    protected void sendError(String error) {
        Utils.addChatMessage("§c" + error);
    }
}