package xyz.revampes.Revamp.modules.impl.dungeon;

import meteordevelopment.orbit.EventHandler;
import net.minecraft.world.item.ItemStack;
import xyz.revampes.Revamp.events.impl.MouseButtonEvent;
import xyz.revampes.Revamp.events.impl.PreUpdateEvent;
import xyz.revampes.Revamp.modules.Module;
import xyz.revampes.Revamp.settings.impl.ButtonSetting;
import xyz.revampes.Revamp.utility.DungeonUtils;
import xyz.revampes.Revamp.utility.HotbarSwapUtils;
import xyz.revampes.Revamp.utility.KeyAction;
import xyz.revampes.Revamp.utility.MessageUtil;
import xyz.revampes.Revamp.utility.Utils;
import xyz.revampes.Revamp.utility.dungeon.map.DungeonTracker;
import xyz.revampes.Revamp.utility.dungeon.map.FloorType;

/**
 * Ported from the 1.21.11 fork (com.revampes.Fault.modules.impl.dungeon.ThornStun).
 *
 * <p>On Floor 4 (Thorn) the spirit animals are stunned by hitting them with a Tribal Spear or a
 * Bone Boomerang. Both weapons keep the stun applied while the use key is held, so this module
 * lets a single right click latch the use key down instead of holding the button for the whole
 * stun: pressing right click with one of those weapons in hand starts the auto-hold, the next
 * right click stops it, and switching away from the weapon or leaving the floor stops it too.
 */
public class ThornStun extends Module {

    private final ButtonSetting afkThornStun = new ButtonSetting("AFK Thorn Stun", true);

    /** Damage weapon of Floor 4 that applies the stun on right click. */
    private static final String TRIBAL_SPEAR = "TRIBAL_SPEAR";
    /** Upgraded Tribal Spear; same stun, so it is accepted too. */
    private static final String STARRED_TRIBAL_SPEAR = "STARRED_TRIBAL_SPEAR";
    private static final String BONE_BOOMERANG = "BONE_BOOMERANG";
    private static final String STARRED_BONE_BOOMERANG = "STARRED_BONE_BOOMERANG";

    /** Raw SDL mouse-button index -> vanilla bind, used when use is bound to a non-default mouse
     * button. SDL numbers the buttons 0=left, 1=middle, 2=right, while {@code keyUse} itself is
     * {@code MOUSE_BUTTON_RIGHT == 1} (left is 0, middle is 2), hence the swap. */
    private static final int[] USE_BIND_BY_BUTTON = {0, 1, 0, 3, 4, 5, 6, 7, 8};

    /** True while the module is holding the use key down for us. */
    private boolean isClicking = false;

    /** Last floor parsed from the sidebar, kept so {@code None} from the tracker does not thrash. */
    private FloorType sidebarFloor = FloorType.None;

    public ThornStun() {
        super("ThornStun", category.Dungeon);
        this.registerSetting(afkThornStun);
    }

    @Override
    public void onEnable() {
        // Re-arming from a clean state keeps a stale hold from a previous session from surviving.
        this.isClicking = false;
        MessageUtil.sendFormattedMessage("ThornStun enabled");
    }

    @Override
    public void onDisable() {
        stopAutoHold(false);
        MessageUtil.sendFormattedMessage("ThornStun disabled");
    }

    @EventHandler
    public void onMouseButton(MouseButtonEvent event) {
        // A screen (ClickGui, inventories, pause menu, ...) owns the mouse: never swallow events
        // there, or every button in the UI stops responding. This mirrors the guard the combat
        // modules use (KillAura#onMouseButton). A latched hold must also be dropped when a screen
        // is opened, otherwise the simulated use key would stay pressed behind the GUI.
        if (mc.gui.screen() != null) {
            stopAutoHold(false);
            return;
        }

        // Only a latched hold or the use button may reach past this point; swallowing unrelated
        // buttons (left click, scroll click, ...) would break normal gameplay input.
        if (!this.isClicking && (!afkThornStun.isToggled() || !isUseButton(event.button))) {
            return;
        }

        if (this.isClicking) {
            // Keep the simulated hold alive: the game would otherwise see our own keyUse release
            // and stop the stun, so both the press and release of the real click are swallowed.
            event.cancel();
            if (event.action == KeyAction.Press) {
                // A second press toggles the hold off.
                stopAutoHold();
            }
            return;
        }

        if (event.action == KeyAction.Press && afkThornStun.isToggled() && isInThornFloor()
                && isHoldingValidWeapon() && isUseButton(event.button)) {
            startAutoHold();
            event.cancel();
        }
    }

    @EventHandler
    public void onPreUpdate(PreUpdateEvent event) {
        // If the hold is latched but no longer valid, release it.
        if (this.isClicking && (!afkThornStun.isToggled() || !isInThornFloor() || !isHoldingValidWeapon())) {
            stopAutoHold(false);
        }
    }

    private void startAutoHold() {
        if (this.isClicking) {
            return;
        }
        this.isClicking = true;
        // Force a fresh transition: setDown(false) then true makes the next client tick emit the
        // (cancelled) release and the (live) press instead of trusting a stale pressed state.
        mc.options.keyUse.setDown(false);
        mc.options.keyUse.setDown(true);
        MessageUtil.sendFormattedMessage("ThornStun auto-hold started");
    }

    private void stopAutoHold() {
        stopAutoHold(true);
    }

    /**
     * Releases the simulated use key. {@code notify} is false for stops the player did not ask for
     * (opening a screen, the module being disabled, leaving the floor) so chat is not spammed.
     */
    private void stopAutoHold(boolean notify) {
        if (!this.isClicking) {
            return;
        }
        this.isClicking = false;
        if (mc.options != null && mc.options.keyUse != null) {
            mc.options.keyUse.setDown(false);
        }
        if (notify) {
            MessageUtil.sendFormattedMessage("ThornStun auto-hold stopped");
        }
    }

    private boolean isHoldingValidWeapon() {
        if (mc.player == null) {
            return false;
        }

        ItemStack mainHandItem = mc.player.getMainHandItem();
        if (mainHandItem == null || mainHandItem.isEmpty()) {
            return false;
        }

        String itemID = getSkyblockID(mainHandItem);
        if (itemID == null) {
            return false;
        }

        return itemID.equals(TRIBAL_SPEAR)
                || itemID.equals(STARRED_TRIBAL_SPEAR)
                || itemID.equals(BONE_BOOMERANG)
                || itemID.equals(STARRED_BONE_BOOMERANG);
    }

    /** SkyBlock id from the item NBT, falling back to the id parsed from the stack's data. */
    private static String getSkyblockID(ItemStack stack) {
        String id = HotbarSwapUtils.getSkyblockID(stack);
        if (id != null && !id.isBlank()) {
            return id.trim().toUpperCase();
        }
        String parsed = Utils.getCustomDataIId(stack.toString());
        if (parsed != null && !parsed.isBlank()) {
            return parsed.trim().toUpperCase();
        }
        return null;
    }

    /**
     * True when {@code button} is the mouse button bound to use.
     *
     * <p>{@link MouseButtonEvent#button} is the raw SDL button index, so with the default binding
     * (right click, {@code MOUSE_BUTTON_RIGHT == 1}) it matches {@code keyUse} directly. A rebind
     * to another mouse button is resolved by mapping the index back to vanilla's numbering.
     */
    private boolean isUseButton(int button) {
        if (mc.options == null || mc.options.keyUse == null) {
            return button == 1;
        }
        int useKey = mc.options.keyUse.getDefaultKey().getValue();
        if (useKey == button) {
            return true;
        }
        return button >= 0 && button < USE_BIND_BY_BUTTON.length && USE_BIND_BY_BUTTON[button] == useKey;
    }

    /**
     * True when the player is in a Catacombs Floor 4 / Master Mode 4 run.
     *
     * <p>{@code DungeonTracker} (driven by {@code DungeonMap}) owns the floor when it is active; when
     * it is not, the sidebar is parsed here so the module works standalone.
     */
    private boolean isInThornFloor() {
        if (!DungeonUtils.isInDungeon()) {
            this.sidebarFloor = FloorType.None;
            return false;
        }

        FloorType floor = DungeonTracker.floor;
        if (floor != FloorType.None) {
            return floor.floorNum == 4;
        }

        return parseSidebarFloor().floorNum == 4;
    }

    /** Reads the {@code The Catacombs (F4)} / {@code (M4)} sidebar line. */
    private FloorType parseSidebarFloor() {
        if (mc.level == null) {
            return FloorType.None;
        }
        for (String line : Utils.getScoreboardSidebarLines()) {
            String plain = Utils.stripColor(line);
            if (!plain.contains("The Catacombs (")) continue;
            int open = plain.indexOf('(');
            int close = plain.indexOf(')', open + 1);
            if (close > open) {
                FloorType parsed = FloorType.byShortName(plain.substring(open + 1, close).trim());
                if (parsed != FloorType.None) {
                    this.sidebarFloor = parsed;
                }
                return parsed;
            }
        }
        return this.sidebarFloor;
    }
}
