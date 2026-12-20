package xyz.revampes.Revamp.commands;

import java.util.ArrayList;
import java.util.List;

import xyz.revampes.Revamp.commands.impl.BindCommand;
import xyz.revampes.Revamp.commands.impl.FarmingCommand;
import xyz.revampes.Revamp.commands.impl.HelpCommand;
import xyz.revampes.Revamp.commands.impl.ItemCommand;
import xyz.revampes.Revamp.commands.impl.MenuCommand;
import xyz.revampes.Revamp.commands.impl.PosCommand;
import xyz.revampes.Revamp.commands.impl.ToggleCommand;

public class CommandManager {
    public static final String PREFIX = ";";

    /**
     * Vanilla command prefix. Only used for commands that opt in via
     * {@link Command#allowsSlashPrefix()}; everything else must be sent to the server as normal
     * so real server commands ({@code /l}, {@code /is}, ...) keep working.
     */
    public static final String SLASH_PREFIX = "/";

    public static List<Command> commands = new ArrayList<>();

    public static BindCommand bindCommand;
    public static HelpCommand helpCommand;
    public static ItemCommand itemCommand;
    public static PosCommand posCommand;
    public static ToggleCommand toggleCommand;
    public static FarmingCommand farmingCommand;
    public static MenuCommand menuCommand;
    /**
     * The command reachable with {@code /} even while {@code Commands} is off, so the menu never
     * becomes unreachable. Derived from {@link Command#runsWithCommandsDisabled()} rather than
     * named here, so opting in stays a property of the command itself.
     */
    public static Command alwaysAvailableWithSlash() {
        for (Command command : commands) {
            if (command.allowsSlashPrefix() && command.runsWithCommandsDisabled()) {
                return command;
            }
        }
        return null;
    }



    public void register() {
        this.addCommand(bindCommand = new BindCommand());
        this.addCommand(helpCommand = new HelpCommand());
        this.addCommand(itemCommand = new ItemCommand());
        this.addCommand(menuCommand = new MenuCommand());
        this.addCommand(posCommand = new PosCommand());
        this.addCommand(toggleCommand = new ToggleCommand());
        this.addCommand(farmingCommand = new FarmingCommand());
    }

    public void addCommand(Command m) {
        commands.add(m);
    }

    public static List<Command> getCommands() {
        return commands;
    }

    public static Command getCommandByName(String input) {
        for (Command c : commands) {
            if (c.getName().equalsIgnoreCase(input) || c.getAliases().equalsIgnoreCase(input)) {
                return c;
            }
        }
        return null;
    }

    /**
     * Resolves the command a chat line refers to, or {@code null} if the line should be sent to
     * the server untouched.
     *
     * <p>{@code ;} matches every command. {@code /} matches only commands that opted into
     * {@link Command#allowsSlashPrefix()}, so client-specific names can be typed with the prefix
     * players expect without shadowing server commands.
     */
    public static Command resolve(String message) {
        String body;
        boolean slash;
        if (message.startsWith(PREFIX)) {
            body = message.substring(PREFIX.length());
            slash = false;
        } else if (message.startsWith(SLASH_PREFIX)) {
            body = message.substring(SLASH_PREFIX.length());
            slash = true;
        } else {
            return null;
        }

        if (body.isBlank()) {
            return null;
        }

        // Match on the name only; arguments must not influence resolution.
        String name = body.split(" ", 2)[0];
        Command command = getCommandByName(name);
        if (command == null) {
            return slash ? null : command;
        }
        if (slash && !command.allowsSlashPrefix()) {
            return null;
        }
        return command;
    }

    /**
     * Finds the slash-prefixed command a mistyped line probably meant, or {@code null}.
     *
     * <p>Used to explain a typo ({@code /revampe}) instead of forwarding it to the server, which
     * rejects it without any feedback. Deliberately conservative: only names close to a command
     * that opted into {@link Command#allowsSlashPrefix()} are reported, so genuine server commands
     * ({@code /l}, {@code /is}, {@code /spawn}, ...) are never intercepted or mistaken for ours.
     */
    public static String findSlashNearMiss(String line) {
        // Arguments are irrelevant: players mistype the name, not the arguments.
        String name = line.split(" ", 2)[0].toLowerCase(java.util.Locale.ROOT);
        if (name.isEmpty()) {
            return null;
        }

        for (Command command : commands) {
            if (!command.allowsSlashPrefix()) {
                continue;
            }
            for (String candidate : new String[]{command.getName(), command.getAliases()}) {
                if (candidate == null || candidate.isEmpty()) {
                    continue;
                }
                candidate = candidate.toLowerCase(java.util.Locale.ROOT);
                if (isNearMiss(name, candidate)) {
                    return command.getName();
                }
            }
        }
        return null;
    }

    /**
     * Whether {@code typed} is a plausible misspelling of {@code expected}.
     *
     * <p>Covers the cases that actually happen at a keyboard: a dropped/duplicated character
     * ({@code revampe}), a transposition ({@code revampse}) or one wrong character. Short names are
     * excluded because a one-character distance there collides with unrelated commands.
     */
    private static boolean isNearMiss(String typed, String expected) {
        if (typed.equals(expected)) {
            return false; // already resolved earlier
        }
        // A prefix of the real name ("revamp" -> "revampes") is the most common typo of all, but
        // only count it when enough of the name was typed to be unambiguous.
        if (expected.startsWith(typed) && typed.length() >= Math.max(4, expected.length() - 2)) {
            return true;
        }
        if (Math.abs(typed.length() - expected.length()) > 1) {
            return false;
        }
        return withinOneEdit(typed, expected);
    }

    /** True when one insertion, deletion, substitution or adjacent transposition makes them equal. */
    private static boolean withinOneEdit(String a, String b) {
        int la = a.length();
        int lb = b.length();
        if (la == lb) {
            int diff = 0;
            int firstDiff = -1;
            for (int i = 0; i < la; i++) {
                if (a.charAt(i) != b.charAt(i)) {
                    diff++;
                    if (firstDiff < 0) {
                        firstDiff = i;
                    }
                    if (diff > 2) {
                        return false;
                    }
                }
            }
            if (diff == 1) {
                return true;
            }
            // One adjacent transposition: "revampse" vs "revampes".
            return diff == 2 && firstDiff + 1 < la
                    && a.charAt(firstDiff) == b.charAt(firstDiff + 1)
                    && a.charAt(firstDiff + 1) == b.charAt(firstDiff);
        }
        // One insertion/deletion: walk both strings until they diverge, then skip one character.
        String longer = la > lb ? a : b;
        String shorter = la > lb ? b : a;
        int i = 0;
        while (i < shorter.length() && longer.charAt(i) == shorter.charAt(i)) {
            i++;
        }
        return longer.regionMatches(i + 1, shorter, i, shorter.length() - i)
                && longer.length() == shorter.length() + 1;
    }

}
