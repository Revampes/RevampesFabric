package xyz.revampes.Revamp.utility;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.resources.Identifier;
import xyz.revampes.Revamp.modules.ModuleManager;

/**
 * Vanilla key mapping that opens the Revampes menu, so the menu can be bound from
 * {@code Options -> Controls -> Key Binds} like any other Minecraft key.
 *
 * <p>This is an <em>additional</em> way in, not a replacement: the {@code ;revampes} command, the
 * {@code /revampes} command and the {@code ClickGui} module's own bind all keep working.
 *
 * <p>It exists because the client's own bind capture could not reliably store a right-hand
 * modifier, whereas this path is Mojang's: the {@code KeyBindsScreen} records whatever key it is
 * given, including {@code Right Shift}, and MC persists it in {@code options.txt} and matches it
 * against the key events the keyboard handler delivers -- no client-side scancode handling, no
 * folding, nothing for us to get wrong.
 *
 * <p>Unbound by default and never given a hard-coded key: the user chooses it in vanilla options.
 * Defaulting it to Shift would either duplicate or steal the {@code ClickGui} module's bind, and
 * two mechanisms fighting over one key is exactly the kind of bug this is meant to avoid.
 */
public final class MenuKeyMapping {

    /** Key-remap category, kept separate from the Croesus keys so the two are easy to tell apart. */
    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath("revampes", "menu"));

    private static final String TRANSLATION_KEY = "key.revampes.open-menu";

    /** {@code InputConstants.UNKNOWN}: registered but unbound until the user assigns a key. */
    private static final int DEFAULT_KEY = InputConstants.UNKNOWN.getValue();

    private static KeyMapping openMenuKey;
    private static boolean registered = false;

    private MenuKeyMapping() {
    }

    public static void register() {
        if (registered) return;
        registered = true;

        openMenuKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                TRANSLATION_KEY,
                InputConstants.Type.KEYBOARD,
                DEFAULT_KEY,
                CATEGORY
        ));
    }

    public static KeyMapping getOpenMenuKey() {
        return openMenuKey;
    }

    /**
     * Polls the key mapping once per client tick and opens the menu when it has just been pressed.
     *
     * <p>Polled rather than event-driven on purpose: in 26.3 the keyboard handler consumes a
     * mapping's key press before {@code GuiKeyEvents} forwards it, so a key assigned in vanilla
     * options can never be observed through the client's own key events. Polling
     * {@link KeyMapping#consumeClick()} is how vanilla itself reads these keys, and it means the
     * assigned key works regardless of what the client's key event routing does.
     */
    public static void tick() {
        KeyMapping key = openMenuKey;
        if (key == null) {
            return;
        }
        if (!key.consumeClick()) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        // Same reachability rule as the chat commands: only take over when nothing is open, or when
        // the screen is chat (where the player could not otherwise see the menu). A container or a
        // pause menu stays put so an accidental press cannot throw away an open chest.
        if (mc.gui.screen() != null && !(mc.gui.screen() instanceof ChatScreen)) {
            return;
        }
        if (ModuleManager.ui == null) {
            return;
        }

        // Same entry point the /revampes command uses, so the UI module stays in sync (it re-opens
        // on enable and closes the screen on disable). UI.tick() installs the deferred screen.
        ModuleManager.ui.enable();
    }
}
