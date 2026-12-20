package xyz.revampes.Revamp.modules.impl.client;

import com.mojang.blaze3d.platform.InputConstants;
import xyz.revampes.Revamp.modules.Module;

public class UngrabMouse extends Module {

    public UngrabMouse() {
        super("UngrabMouse", "释放鼠标", category.Client);
    }

    @Override
    public void onEnable() {
        // 26.3 replaced GLFW's glfwSetInputMode(GLFW_CURSOR, GLFW_CURSOR_NORMAL) with
        // MouseHandler#releaseMouse (SDL3 moved the cursor state into MouseHandler).
        mc.mouseHandler.releaseMouse();
    }

    @Override
    public void onDisable() {
        // Re-centre the cursor while re-grabbing, mirroring the old
        // glfwSetCursorPos(centre) + glfwFocusWindow pair.
        InputConstants.grabMouse(
                mc.getWindow(),
                mc.getWindow().getWidth() / 2.0,
                mc.getWindow().getHeight() / 2.0);
    }
}