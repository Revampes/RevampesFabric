package xyz.revampes.Revamp.gui.component.impl;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import com.mojang.blaze3d.platform.InputConstants;
import xyz.revampes.Revamp.gui.LiquidGlassStyle;
import xyz.revampes.Revamp.gui.component.Component;
import xyz.revampes.Revamp.modules.ModuleManager;
import xyz.revampes.Revamp.modules.impl.client.UI;
import xyz.revampes.Revamp.settings.impl.KeyBindSetting;
import xyz.revampes.Revamp.utility.RenderUtils;

import java.awt.*;

import static xyz.revampes.Revamp.Revampes.mc;

public class KeyBindComponent extends Component {
    private final KeyBindSetting setting;
    private boolean listening;

    public KeyBindComponent(KeyBindSetting setting, float x, float y, float width, float height) {
        super(x, y, width, height);
        this.setting = setting;
        this.listening = false;
    }

    @Override
    public void render(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        boolean isLight = ModuleManager.ui.clickGuiColor.getValue() == 0;
        float boxWidth = 72;
        float boxHeight = Math.min(24, height - 2);
        float boxX = x + width - boxWidth - 8;
        float boxY = y + (height - boxHeight) / 2f;
        isHovered = mouseX >= boxX && mouseX <= boxX + boxWidth && mouseY >= boxY && mouseY <= boxY + boxHeight;

        String text = listening ? (UI.lang.getValue() == 1 ? "请按下按键" : "Listening...") : setting.getKeyText();
        context.text(mc.font, UI.lang.getValue() == 1 ? "绑定" : setting.getName(), (int) (x + 2), (int) (y + height / 2 - 4), LiquidGlassStyle.isEnabled() ? LiquidGlassStyle.textColor() : isLight ? Color.BLACK.getRGB() : Color.WHITE.getRGB(), false);

        RenderUtils.drawRoundedRect(context, boxX, boxY, boxWidth, boxHeight, 7,
                isHovered || listening ? (isLight ? 0xFFE4E6E8 : 0xFF383838) : (isLight ? 0xFFF1F1F1 : 0xFF2A2A2A));
        RenderUtils.drawRoundedBorder(context, boxX, boxY, boxWidth, boxHeight, 7,
                isLight ? 0xFFDDDDDD : 0xFF414141);
        int textX = (int) (boxX + (boxWidth - mc.font.width(text)) / 2f);
        context.text(mc.font, net.minecraft.network.chat.Component.literal(text), textX,
                (int) (boxY + boxHeight / 2 - 4), isLight ? Color.BLACK.getRGB() : Color.WHITE.getRGB(), false);
    }


    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!listening) return false;

        // A key press that carries no scancode cannot describe a physical key, so it is not a
        // bind: storing it wrote 0 (rendered "None") and silently threw the dialog away.
        if (keyCode <= 0) return false;

        // Escape clears the bind rather than cancelling the dialog, matching the rest of the menu
        // (Esc is the "none" key everywhere else).
        if (keyCode == InputConstants.KEY_ESCAPE) {
            setting.setKeycode(0);
            listening = false;
            return true;
        }

        // Stored as the raw scancode: InputConstants.isKeyDown indexes SDL's keyboard state by
        // scancode and Type.KEYBOARD.getOrCreate decodes scancodes to display names, so this is the
        // value both the detector and the label expect. Folding right-hand modifiers onto their
        // left-hand twins here is what made a Right Shift bind read back as "None".
        setting.setKeycode(keyCode);
        listening = false;
        return true;
    }

    public void mouseClicked(double mouseX, double mouseY, int button) {
        float boxWidth = 72;
        float boxHeight = Math.min(24, height - 2);
        float boxX = x + width - boxWidth - 8;
        float boxY = y + (height - boxHeight) / 2f;
        // Cropped to the card, so a row scrolled out of view cannot start listening off-screen:
        // the screen would then consume every later key press for an invisible dialog.
        boolean inBox = mouseX >= boxX && mouseX <= boxX + boxWidth
                && mouseY >= boxY && mouseY <= boxY + boxHeight;
        if (inBox) {
            if (button == 0) {
                // Left click is the only way to start listening *and* the way to cancel it.
                listening = !listening;
            } else if (button > 0) {
                // Any other button inside the box is a bind attempt, not a cancel: right-clicking
                // used to silently abandon the dialog, which is why binding the right mouse button
                // could never work. Mouse buttons are stored as 1000 + button, mirroring Module.
                // Buttons are 0-based as delivered by MouseButtonEvent (left = 0).
                setting.setKeycode(1000 + button);
                listening = false;
            }
        } else if (listening) {
            listening = false;
        }
    }

    public boolean isListening() {
        return listening;
    }
}
