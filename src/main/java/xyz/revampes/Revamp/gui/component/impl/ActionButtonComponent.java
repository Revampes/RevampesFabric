package xyz.revampes.Revamp.gui.component.impl;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import xyz.revampes.Revamp.gui.LiquidGlassStyle;
import xyz.revampes.Revamp.gui.component.Component;
import xyz.revampes.Revamp.modules.impl.client.UI;
import xyz.revampes.Revamp.settings.impl.ActionButtonSetting;
import xyz.revampes.Revamp.utility.RenderUtils;

import static xyz.revampes.Revamp.Revampes.mc;

public class ActionButtonComponent extends Component {
    private static final float BUTTON_WIDTH = 72;
    private static final float BUTTON_HEIGHT = 22;
    private static final float RIGHT_INSET = 8;

    private final ActionButtonSetting setting;

    public ActionButtonComponent(ActionButtonSetting setting, float x, float y, float width, float height) {
        super(x, y, width, height);
        this.setting = setting;
    }

    private float buttonX() {
        return x + width - BUTTON_WIDTH - RIGHT_INSET;
    }

    private float buttonY() {
        return y + (height - BUTTON_HEIGHT) / 2f;
    }

    @Override
    public void render(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        if (!isVisible()) return;
        float buttonWidth = BUTTON_WIDTH;
        float buttonHeight = BUTTON_HEIGHT;
        float buttonX = buttonX();
        float buttonY = buttonY();
        isHovered = mouseX >= buttonX && mouseX <= buttonX + buttonWidth
                && mouseY >= buttonY && mouseY <= buttonY + buttonHeight;
        boolean isLight = UI.clickGuiColor.getValue() == 0;
        int text = isLight ? 0xFF17191C : 0xFFF2F2F2;
        context.text(mc.font, setting.getTransName(), (int) (x + 4), (int) (y + height / 2 - 4), text, false);
        RenderUtils.drawRoundedRect(context, buttonX, buttonY, buttonWidth, buttonHeight, 7,
                isLight ? (isHovered ? 0xFFE2E5E7 : 0xFFF1F1F1) : (isHovered ? 0xFF353535 : 0xFF2C2C2C));
        RenderUtils.drawRoundedBorder(context, buttonX, buttonY, buttonWidth, buttonHeight, 7,
                isLight ? 0xFFDDDDDD : 0xFF444444);
        String action = UI.lang.getValue() == 1 ? "执行" : "Run";
        context.text(mc.font, action, (int) (buttonX + (buttonWidth - mc.font.width(action)) / 2f),
                (int) (buttonY + (buttonHeight - 8) / 2f), text, false);
    }

    @Override public boolean keyPressed(int keyCode, int scanCode, int modifiers) { return false; }

    @Override public boolean isVisible() { return setting.isVisible(); }

    @Override
    public void mouseClicked(double mouseX, double mouseY, int button) {
        float buttonX = buttonX();
        float buttonY = buttonY();
        if (button == 0 && mouseX >= buttonX && mouseX <= buttonX + BUTTON_WIDTH
                && mouseY >= buttonY && mouseY <= buttonY + BUTTON_HEIGHT) setting.run();
    }
}
