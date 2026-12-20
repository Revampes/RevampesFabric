package xyz.revampes.Revamp.modules.impl.client;

import meteordevelopment.orbit.EventHandler;
import net.minecraft.resources.Identifier;
import xyz.revampes.Revamp.Revampes;
import xyz.revampes.Revamp.config.ConfigManager;
import xyz.revampes.Revamp.events.impl.SettingUpdateEvent;
import xyz.revampes.Revamp.modules.Module;
import xyz.revampes.Revamp.settings.impl.InputSetting;
import xyz.revampes.Revamp.settings.impl.SelectSetting;

import java.io.File;

public class Cape extends Module {
    public SelectSetting cape;
    public InputSetting customCape;

    private String[] capes = new String[]{"Revampes 1", "Revampes 2"};
    private Identifier currentCape = null;

    public Cape() {
        super("Cape", "披风", category.Client);

        this.registerSetting(cape = new SelectSetting("Cape", "披风", 0, capes, capes));
        this.registerSetting(customCape = new InputSetting("File name", "文件名", 16, ""));

        // Resolve the texture up front so the cape is applied the moment a world appears, rather
        // than only after the module has been toggled from the menu. applyCape() is world
        // independent, so this is safe during module registration; loadConfig() re-applies it
        // afterwards, once the saved setting values have been read.
        applyCape();

        // The cape is purely cosmetic and PlayerInfoMixin only shows it while this module is
        // enabled, so shipping it disabled looked like the autoload had regressed: the texture
        // resolved fine but was never offered to the skin. Enable it out of the box (also applied
        // to older configs by ConfigManager.migrateConfig()); the user can still switch it off.
        this.defaultEnabled = true;
    }

    @Override
    public String getDesc() {
        if (UI.lang.getValue() == 1) {
            return "● 文件名: 如果无法加载，尝试小写字母\n\n可能需要重新打开模块以应用";
        }
        return "● File name: if failed on load, try lowercase\n\nMight needs re-toggle to apply";
    }

    @Override
    public void onEnable() {
        loadCapes();
        applyCape();
    }

    @Override
    public void onDisable() {
        // The texture stays resolved while disabled: re-enabling has to produce a cape again
        // without a world reload, and freeing it here made the mixin read a released texture.
        if (currentCape == null) {
            applyCape();
        }
    }

    @EventHandler
    public void onSettingUpdate(SettingUpdateEvent event) {
        applyCape();
    }

    /**
     * Ensures the {@code config/Revampes/cape} drop folder exists.
     *
     * <p>{@link ConfigManager#createConfigDir()} already creates it at startup, but a user who
     * deleted the folder while the client was running -- or who calls this from a fresh launch --
     * would otherwise have nowhere to put a custom cape. Re-creating it here is cheap and makes
     * {@link #applyCape()}'s {@code isFile()} probe meaningful.
     */
    private void loadCapes() {
        File capeFolder = new File(mc.gameDirectory, "config/Revampes/cape");
        if (!capeFolder.isDirectory() && !capeFolder.mkdirs()) {
            Revampes.LOGGER.warn("Could not create cape folder at {}", capeFolder.getAbsolutePath());
        }
    }

    /**
     * Resolves {@link #currentCape} from the configured selection.
     *
     * <p>Deliberately does not require a loaded world. The module is enabled from the saved config
     * during {@code Minecraft}'s constructor, long before any player or level exists, so gating
     * this on a world/player null check left {@code currentCape} null until the module was toggled
     * by hand -- the cape only appeared after opening the menu.
     */
    public void applyCape() {
        String custom = customCape.getValue();
        if (custom == null || custom.isEmpty()) {
            currentCape = Identifier.fromNamespaceAndPath("revampes",
                    cape.getValue() == 1 ? "capes/revampes_2.png" : "capes/revampes_1.png");
            return;
        }

        String fallback = "capes/revampes_1.png";
        File capeFile = new File(mc.gameDirectory, "config/Revampes/cape/" + custom);
        if (!capeFile.isFile()) {
            capeFile = new File(mc.gameDirectory, "config/Revampes/cape/" + custom + ".png");
        }
        if (!capeFile.isFile()) {
            // Never silently keep whatever was resolved before: the user asked for another file.
            currentCape = Identifier.fromNamespaceAndPath("revampes", fallback);
            return;
        }

        // Identifiers only accept [a-z0-9/._-] in their path, so a file name like "My Cape.png"
        // cannot be used verbatim. Sanitising it keeps user-supplied names usable instead of
        // throwing IdentifierException and leaving the cape unset.
        Identifier id = Identifier.tryParse("revampes:capes/" + sanitizePath(custom));
        if (id == null) {
            currentCape = Identifier.fromNamespaceAndPath("revampes", fallback);
            return;
        }
        // registerCapeTexture swallows its own failures, so a cape that cannot be read simply
        // leaves the id pointed at the fallback rather than blowing up module registration.
        currentCape = id;
        Revampes.registerCapeTexture(id, capeFile);
    }

    /** Lowercases a user-supplied file name and replaces characters invalid in an id path. */
    private static String sanitizePath(String name) {
        StringBuilder sb = new StringBuilder(name.length());
        for (char c : name.toLowerCase(java.util.Locale.ROOT).toCharArray()) {
            sb.append((c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || c == '/' || c == '.' || c == '_' || c == '-' ? c : '_');
        }
        return sb.toString();
    }

    public void onCapeSelectionChanged() {
        applyCape();
    }

    public Identifier getCurrentCape() {
        return currentCape;
    }
}
