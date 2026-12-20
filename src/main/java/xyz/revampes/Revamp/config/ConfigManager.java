package xyz.revampes.Revamp.config;

import com.google.gson.*;
import net.minecraft.client.Minecraft;
import xyz.revampes.Revamp.modules.ModuleManager;
import xyz.revampes.Revamp.settings.Setting;
import xyz.revampes.Revamp.settings.impl.*;
import xyz.revampes.Revamp.utility.Input;
import xyz.revampes.Revamp.modules.Module;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.SimpleDateFormat;
import java.util.*;

public class ConfigManager {
    private static final Path CONFIG_DIR = Minecraft.getInstance().gameDirectory.toPath().resolve("config/Revampes/");
    private static final Path CAPE_DIR = Minecraft.getInstance().gameDirectory.toPath().resolve("config/Revampes/cape");
    private static final Path DEFAULT_CONFIG = CONFIG_DIR.resolve("default.json");
    private static final Path SERVER_CONFIG = CONFIG_DIR.resolve("servers.json");
    private static final Path WAYPOINTS_DIR = CONFIG_DIR.resolve("FarmingWaypoints");
    private static final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    private static JsonObject serverConfig;
    private static boolean firstDefaultConfigMissing;
    private static boolean languagePromptCompleted;

    /**
     * Bumped when a module's opt-in default changes and the change must also apply to configs that
     * already saved the old value. Stored in the config file so each migration runs exactly once
     * and a user's later choice (e.g. turning {@code Commands} back off) is respected.
     */
    private static final String MIGRATION_KEY = "_configVersion";
    private static final int CONFIG_VERSION = 1;


    public static void createConfigDir() {
        try {
            Files.createDirectories(CONFIG_DIR);
            Files.createDirectories(CAPE_DIR);
            Files.createDirectories(WAYPOINTS_DIR);
        } catch (IOException e) {
            System.err.println("Failed to create config directories: " + e.getMessage());
        }
    }


    public static int validateWaypoints(List<double[]> waypoints) {
        for (int i = 1; i < waypoints.size(); i++) {
            double[] prev = waypoints.get(i - 1);
            double[] curr = waypoints.get(i);
            boolean sameX = Math.abs(prev[0] - curr[0]) < 0.5;
            boolean sameZ = Math.abs(prev[2] - curr[2]) < 0.5;
            if (!sameX && !sameZ) {
                return i + 1;
            }
        }
        return -1;
    }


    public static boolean saveWaypoints(String name, List<double[]> waypoints) {
        Path file = WAYPOINTS_DIR.resolve(name + ".json");
        JsonArray array = new JsonArray();
        for (double[] wp : waypoints) {
            JsonObject obj = new JsonObject();
            obj.addProperty("x", wp[0]);
            obj.addProperty("y", wp[1]);
            obj.addProperty("z", wp[2]);
            array.add(obj);
        }
        try (Writer writer = Files.newBufferedWriter(file)) {
            gson.toJson(array, writer);
            return true;
        } catch (IOException e) {
            System.err.println("Failed to save waypoints '" + name + "': " + e.getMessage());
            return false;
        }
    }


    public static List<double[]> loadWaypoints(String name) {
        Path file = WAYPOINTS_DIR.resolve(name + ".json");
        if (!Files.exists(file)) {
            System.err.println("Waypoint file not found: " + name);
            return null;
        }
        try (Reader reader = Files.newBufferedReader(file)) {
            JsonElement element = gson.fromJson(reader, JsonElement.class);
            if (element == null || !element.isJsonArray()) return null;

            List<double[]> waypoints = new ArrayList<>();
            for (JsonElement el : element.getAsJsonArray()) {
                JsonObject obj = el.getAsJsonObject();
                waypoints.add(new double[]{
                        obj.get("x").getAsDouble(),
                        obj.get("y").getAsDouble(),
                        obj.get("z").getAsDouble()
                });
            }
            return waypoints;
        } catch (IOException e) {
            System.err.println("Failed to load waypoints '" + name + "': " + e.getMessage());
            return null;
        }
    }


    public static void loadServerConfig() {
        if (!Files.exists(SERVER_CONFIG)) {
            serverConfig = new JsonObject();
            serverConfig.add("ignore", new JsonArray());
            serverConfig.addProperty("saved_server", "");
            saveServerConfig();
            return;
        }
        try (Reader reader = Files.newBufferedReader(SERVER_CONFIG)) {
            JsonElement element = gson.fromJson(reader, JsonElement.class);
            if (element == null || element.isJsonNull()) {
                serverConfig = new JsonObject();
                serverConfig.add("ignore", new JsonArray());
                serverConfig.addProperty("saved_server", "");
                saveServerConfig();
            } else {
                serverConfig = element.getAsJsonObject();
                cleanExpiredIgnoredServers();
            }
        } catch (IOException e) {
            System.err.println("Failed to load server config: " + e.getMessage());
            serverConfig = new JsonObject();
            serverConfig.add("ignore", new JsonArray());
            serverConfig.addProperty("saved_server", "");
        }
    }

    public static void saveServerConfig() {
        try (Writer writer = Files.newBufferedWriter(SERVER_CONFIG)) {
            gson.toJson(serverConfig, writer);
        } catch (IOException e) {
            System.err.println("Failed to save server config: " + e.getMessage());
        }
    }

    public static void cleanExpiredIgnoredServers() {
        if (serverConfig == null || !serverConfig.has("ignore")) return;
        JsonArray validServers = new JsonArray();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        for (JsonElement element : serverConfig.getAsJsonArray("ignore")) {
            try {
                String entry = element.getAsString();
                String[] parts = entry.split("\\|", 2);
                if (parts.length == 2) {
                    Date recordTime = sdf.parse(parts[1]);
                    long hours = (System.currentTimeMillis() - recordTime.getTime()) / (1000 * 60 * 60);
                    if (hours <= 12) validServers.add(entry);
                }
            } catch (Exception ignored) {
            }
        }
        serverConfig.add("ignore", validServers);
        saveServerConfig();
    }

    public static List<String> getIgnoredServers() {
        if (serverConfig == null || !serverConfig.has("ignore")) return new ArrayList<>();
        List<String> servers = new ArrayList<>();
        for (JsonElement element : serverConfig.getAsJsonArray("ignore")) {
            servers.add(element.getAsString().split("\\|")[0]);
        }
        return servers;
    }

    public static void addIgnoredServer(String server) {
        if (serverConfig == null) return;
        JsonArray servers = serverConfig.has("ignore") ?
                serverConfig.getAsJsonArray("ignore") : new JsonArray();
        servers.add(server + "|" + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()));
        serverConfig.add("ignore", servers);
        saveServerConfig();
    }

    public static void removeIgnoredServer(String server) {
        if (serverConfig == null || !serverConfig.has("ignore")) return;
        JsonArray newServers = new JsonArray();
        for (JsonElement element : serverConfig.getAsJsonArray("ignore")) {
            if (!element.getAsString().startsWith(server + "|")) newServers.add(element);
        }
        serverConfig.add("ignore", newServers);
        saveServerConfig();
    }

    public static String getSavedServer() {
        if (serverConfig == null || !serverConfig.has("saved_server")) return "";
        return serverConfig.get("saved_server").getAsString();
    }

    public static void setSavedServer(String server) {
        if (serverConfig == null) return;
        serverConfig.addProperty("saved_server", server);
        saveServerConfig();
    }


    public static void saveConfig() {
        try (Writer writer = Files.newBufferedWriter(DEFAULT_CONFIG)) {
            JsonObject config = new JsonObject();
            // Record the schema version on every save, otherwise the marker written by
            // migrateConfig() would be dropped here and the migration would re-run (and silently
            // re-enable Commands) on every launch.
            config.addProperty(MIGRATION_KEY, CONFIG_VERSION);
            for (Module module : ModuleManager.getModules()) {
                if (module.ignoreOnSave) continue;
                JsonObject moduleObject = new JsonObject();
                // ClickGui is a screen, not a feature: it must never be restored as "enabled" on
                // startup, or the menu would pop open on game load. It used to be saved as
                // explicitly disabled, which also meant every SettingUpdateEvent-triggered save
                // (including the one fired by the very toggle that opened it) wrote "enabled:
                // false" and the module could never stay on. Skipping it entirely preserves the
                // keybind without corrupting the open/closed state.
                if (module.getName().equalsIgnoreCase("ClickGui")) continue;
                moduleObject.addProperty("enabled", module.isEnabled());
                moduleObject.addProperty("keybind", module.getKeycode());
                moduleObject.addProperty("hidden", module.isHidden());
                JsonObject settingsObject = new JsonObject();
                for (Setting setting : module.getSettings()) {
                    if (setting instanceof SliderSetting) {
                        if (((SliderSetting) setting).isRange()) {
                            settingsObject.addProperty(setting.getName(),
                                    ((SliderSetting) setting).getInputMin() + "-" + ((SliderSetting) setting).getInputMax());
                        } else {
                            settingsObject.addProperty(setting.getName(), ((SliderSetting) setting).getInput());
                        }
                    } else if (setting instanceof SelectSetting) {
                        settingsObject.addProperty(setting.getName(), ((SelectSetting) setting).getValue());
                    } else if (setting instanceof MultiSelectSetting) {
                        settingsObject.addProperty(setting.getName(),
                                String.join(",", ((MultiSelectSetting) setting).getSelectedNames()));
                    } else if (setting instanceof KeyBindSetting keybind) {
                        if (keybind.isStandalone()) {
                            settingsObject.addProperty(setting.getName(), keybind.getKeycode());
                        }
                    } else if (setting instanceof ButtonSetting) {
                        settingsObject.addProperty(setting.getName(), ((ButtonSetting) setting).isToggled());
                    } else if (setting instanceof InputSetting) {
                        settingsObject.addProperty(setting.getName(), ((InputSetting) setting).getValue());
                    } else if (setting instanceof ColorSetting) {
                        settingsObject.addProperty(setting.getName(), ((ColorSetting) setting).getHex());
                    }
                }
                moduleObject.add("settings", settingsObject);
                config.add(module.getName(), moduleObject);
            }
            gson.toJson(config, writer);
        } catch (IOException e) {
            System.err.println("Failed to save config: " + e.getMessage());
        }
    }

    public static void loadConfig() {
        if (!Files.exists(DEFAULT_CONFIG)) {
            firstDefaultConfigMissing = true;
            enableDefaultModules();
            if (ModuleManager.cape != null) {
                ModuleManager.cape.applyCape();
            }
            return;
        }
        try (Reader reader = Files.newBufferedReader(DEFAULT_CONFIG)) {
            JsonObject config = gson.fromJson(reader, JsonObject.class);
            if (config == null) {
                if (ModuleManager.cape != null) {
                    ModuleManager.cape.applyCape();
                }
                return;
            }
            migrateConfig(config);
            for (Module module : ModuleManager.getModules()) {
                if (!config.has(module.getName())) {
                    if (module.defaultEnabled && !module.isEnabled()) module.enable();
                    continue;
                }
                JsonObject moduleObject = config.getAsJsonObject(module.getName());
                if (moduleObject.get("enabled").getAsBoolean() && !module.isEnabled()) {
                    module.enable();
                } else if (!moduleObject.get("enabled").getAsBoolean() && module.isEnabled()) {
                    module.disable();
                }
                // A value read from disk may predate 26.3's switch to scancodes, so it is
                // normalised here -- and only here. setBind itself stores what it is given, because
                // binds captured from the menu are already correct scancodes.
                if (moduleObject.has("keybind")) module.setBind(Input.legacyBind(moduleObject.get("keybind").getAsInt()));
                if (moduleObject.has("hidden")) module.setHidden(moduleObject.get("hidden").getAsBoolean());
                if (!moduleObject.has("settings")) continue;
                JsonObject settingsObject = moduleObject.getAsJsonObject("settings");
                for (Setting setting : module.getSettings()) {
                    if (!settingsObject.has(setting.getName())) continue;
                    if (setting instanceof SliderSetting slider) {
                        String raw = settingsObject.get(setting.getName()).getAsString();
                        if (slider.isRange()) {
                            String[] parts = raw.split("-");
                            if (parts.length == 2) {
                                try {
                                    slider.setInputMin(Double.parseDouble(parts[0]));
                                    slider.setInputMax(Double.parseDouble(parts[1]));
                                } catch (NumberFormatException e) {
                                    System.err.println("Invalid range for " + setting.getName() + ": " + raw);
                                }
                            }
                        } else {
                            slider.setInput(Double.parseDouble(raw));
                        }
                    } else if (setting instanceof SelectSetting) {
                        ((SelectSetting) setting).setValue(settingsObject.get(setting.getName()).getAsDouble());
                    } else if (setting instanceof MultiSelectSetting multi) {
                        String raw = settingsObject.get(setting.getName()).getAsString();
                        multi.setSelectedNames(raw.isEmpty() ? List.of() : List.of(raw.split(",")));
                    } else if (setting instanceof KeyBindSetting keybind) {
                        // Module binds are stored as "keybind" above; only extra binds live in settings.
                        if (keybind.isStandalone()) {
                            keybind.setKeycode(settingsObject.get(setting.getName()).getAsInt());
                        }
                    } else if (setting instanceof ButtonSetting) {
                        ((ButtonSetting) setting).setEnabled(settingsObject.get(setting.getName()).getAsBoolean());
                    } else if (setting instanceof InputSetting) {
                        ((InputSetting) setting).setValue(settingsObject.get(setting.getName()).getAsString());
                    } else if (setting instanceof ColorSetting) {
                        ((ColorSetting) setting).setHex(settingsObject.get(setting.getName()).getAsString());
                    }
                }
            }
        } catch (IOException e) {
            System.err.println("Failed to load config: " + e.getMessage());
        }
        // The cape is resolved from a saved setting, but module construction (and the first
        // applyCape()) happens before this method has read the config. Re-resolve now that the
        // saved selection is in place, so the cape is correct on the first world join instead of
        // only after the module has been toggled from the menu.
        if (ModuleManager.cape != null) {
            ModuleManager.cape.applyCape();
        }
    }

    public static boolean shouldShowLanguagePrompt() {
        return firstDefaultConfigMissing && !languagePromptCompleted;
    }

    public static void completeLanguagePrompt() {
        languagePromptCompleted = true;
        firstDefaultConfigMissing = false;
    }

    /**
     * Brings an already-saved config up to {@link #CONFIG_VERSION}.
     *
     * <p>{@link #enableDefaultModules()} only covers modules that are absent from the file, so it
     * cannot fix a module an older build wrote as {@code enabled: false}. The chat-command hook is
     * gated behind the {@code Commands} module, and it shipped disabled: every existing config kept
     * that value, which left {@code ;help} and {@code /revampes} forwarding to the server and the
     * menu unreachable from chat. The stored version makes this run once, so switching the module
     * back off afterwards sticks.
     */
    private static void migrateConfig(JsonObject config) {
        JsonElement versionElement = config.get(MIGRATION_KEY);
        int version = versionElement != null && versionElement.isJsonPrimitive()
                ? versionElement.getAsInt() : 0;
        if (version >= CONFIG_VERSION) {
            return;
        }

        if (version < 1) {
            // v1: opt every existing config into the chat commands and the cosmetic cape, both of
            // which used to ship disabled and therefore never worked until toggled by hand.
            forceEnable(config, "Commands");
            forceEnable(config, "Cape");
        }

        config.addProperty(MIGRATION_KEY, CONFIG_VERSION);
    }

    /** Sets {@code enabled: true} on a saved module entry, if one exists. */
    private static void forceEnable(JsonObject config, String moduleName) {
        JsonElement module = config.get(moduleName);
        if (module != null && module.isJsonObject()) {
            module.getAsJsonObject().addProperty("enabled", true);
        }
    }

    /**
     * Applies the modules whose IQAddons counterpart ships enabled, for a module that has
     * no saved entry yet (fresh install or a newly added module).
     */
    private static void enableDefaultModules() {
        for (Module module : ModuleManager.getModules()) {
            if (module.defaultEnabled && !module.isEnabled()) {
                module.enable();
            }
        }
    }
}
