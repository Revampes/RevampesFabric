package xyz.revampes.Revamp.utility;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import xyz.revampes.Revamp.events.impl.GuiKeyEvents;
import xyz.revampes.Revamp.mixin.accessor.KeyMappingAccessor;

public class Input {
    private static final boolean[] keys = new boolean[512];
    private static final boolean[] buttons = new boolean[16];

    private Input() {
    }

    public static void setKeyState(int key, boolean pressed) {
        if (key >= 0 && key < keys.length) keys[key] = pressed;
    }

    public static void setButtonState(int button, boolean pressed) {
        if (button >= 0 && button < buttons.length) buttons[button] = pressed;
    }

    public static int getKey(KeyMapping bind) {
        return ((KeyMappingAccessor) bind).getKey().getValue();
    }

    public static KeyMapping getKeyBindingFromCode(int keyCode) {
        for (KeyMapping keyBinding : Minecraft.getInstance().options.keyMappings) {
            if (keyBinding.getDefaultKey().getValue() == keyCode) {
                return keyBinding;
            }
        }
        return null;
    }

    public static void setKeyState(KeyMapping bind, boolean pressed) {
        setKeyState(getKey(bind), pressed);
    }

    public static boolean isPressed(KeyMapping bind) {
        return isKeyPressed(getKey(bind));
    }

    public static boolean isKeyPressed(int key) {
        if (!GuiKeyEvents.canUseKeys) return false;

        if (key == InputConstants.UNKNOWN.getValue()) return false;
        return key < keys.length && keys[key];
    }

    public static boolean isButtonPressed(int button) {
        if (button == -1) return false;
        return button < buttons.length && buttons[button];
    }

    public static int getModifier(int key) {
        return switch (key) {
            case InputConstants.KEY_LSHIFT, InputConstants.KEY_RSHIFT -> InputConstants.MOD_SHIFT;
            case InputConstants.KEY_LCONTROL, InputConstants.KEY_RCONTROL -> InputConstants.MOD_CONTROL;
            case InputConstants.KEY_LALT, InputConstants.KEY_RALT -> InputConstants.MOD_ALT;
            case InputConstants.KEY_LGUI, InputConstants.KEY_RGUI -> InputConstants.MOD_SUPER;
            default -> 0;
        };
    }

    /**
     * Folds binds saved by older GLFW-based builds onto the SDL scancode that now produces the
     * same physical key.
     *
     * <p>Under GLFW a key was stored as its <em>key code</em>; 26.3 stores the SDL
     * <em>scancode</em> instead. The two disagree for the right-hand modifiers:
     * {@code InputConstants.KEY_RSHIFT} is 229, which is GLFW's {@code GLFW_KEY_RIGHT_SHIFT} but
     * is also SDL's {@code SDL_SCANCODE_RSHIFT}, so a stored 229 already means "right shift" and
     * must be left alone. The old right-shift key code, 344, is the value that mapped onto
     * {@code SDL_SCANCODE_LSHIFT} (225) -- which is why configs written by those builds opened the
     * menu on the wrong key. Only those out-of-range legacy key codes are rewritten here.
     *
     * <p>Deliberately does not touch anything in the scancode range: 229/230/231/228 are all real
     * keys that SDL reports and that {@link InputConstants#isKeyDown(int)} observes, so rewriting
     * them would make binding "Right Shift" store "Left Shift" and the row would show the wrong
     * key.
     */
    public static int legacyBind(int keyCode) {
        return switch (keyCode) {
            // GLFW right-hand key codes from pre-26.3 configs.
            case 344 -> InputConstants.KEY_LSHIFT;
            case 345 -> InputConstants.KEY_LCONTROL;
            case 346 -> InputConstants.KEY_LALT;
            case 347 -> InputConstants.KEY_LGUI;
            default -> keyCode;
        };
    }

    /**
     * 26.3 replaced GLFW with SDL3; {@link InputConstants#isKeyDown(int)} fronts both
     * keyboard and mouse-button state now (the GLFW window handle is gone).
     */
    public static boolean isKeyDown(int keyCode) {
        return InputConstants.isKeyDown(keyCode);
    }
}