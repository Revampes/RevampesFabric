package xyz.revampes.Revamp.gui.component.impl;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import xyz.revampes.Revamp.gui.LiquidGlassStyle;
import xyz.revampes.Revamp.gui.component.Component;
import xyz.revampes.Revamp.modules.ModuleManager;
import xyz.revampes.Revamp.settings.impl.ButtonSetting;
import xyz.revampes.Revamp.utility.RenderUtils;

import java.awt.*;

import static xyz.revampes.Revamp.Revampes.mc;

public class ButtonComponent extends Component {
    private final ButtonSetting setting;

    public ButtonComponent(ButtonSetting setting, float x, float y, float width, float height) {
        super(x, y, width, height);
        this.setting = setting;
    }

    /** Drawn switch rectangle. Shared with {@link #mouseClicked} so the hitbox cannot drift. */
    private float switchX() {
        return x + width - 38;
    }

    private float switchY() {
        return y + (height - 16) / 2f;
    }

    @Override
    public boolean isHovered(double mouseX, double mouseY) {
        float switchX = switchX();
        float switchY = switchY();
        return mouseX >= switchX && mouseX <= switchX + 28 && mouseY >= switchY && mouseY <= switchY + 16;
    }

    @Override
    public void render(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        if (!isVisible()) {
            return;
        }
        boolean isLight = ModuleManager.ui.clickGuiColor.getValue() == 0;
        isHovered = isHovered(mouseX, mouseY);
        context.text(mc.font, setting.getTransName(), (int) (x + 4), (int) (y + height / 2 - 4),
                LiquidGlassStyle.textColor(), false);
        float switchX = switchX();
        float switchY = switchY();
        RenderUtils.drawRoundedRect(context, switchX, switchY, 28, 16, 8,
                setting.isToggled() ? (isLight ? 0xFF8A939A : 0xFFB4B4B4)
                        : (isLight ? 0xFFDADADA : 0xFF3A3A3A));
        RenderUtils.drawRoundedRect(context, setting.isToggled() ? switchX + 14 : switchX + 2,
                switchY + 2, 12, 12, 6,
                setting.isToggled() ? 0xFFFFFFFF : (isLight ? 0xFFFFFFFF : 0xFF858585));
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return false;
    }

    /**
     * Applies a click that landed inside this row.
     *
     * <p>Only the left button acts. Every other setting component checks the button, and so does
     * {@link xyz.revampes.Revamp.gui.component.impl.ModuleComponent} (right button = collapse,
     * middle = hide), but this one used to ignore it entirely: right-clicking a module to collapse
     * it hit the settings row above the card first, toggling whichever setting sat under the
     * cursor, and because {@code ClickGui} returns as soon as a setting consumes the click the
     * module never collapsed. Middle-clicking did the same, silently flipping a setting.
     *
     * <p>The hit test is cropped to the visible card for the same reason
     * {@code KeyBindComponent} crops its box: a row scrolled out of view still has a laid-out
     * {@code y}, so an unchecked click could reach a control the player cannot see.
     */
    @Override
    public void mouseClicked(double mouseX, double mouseY, int button) {
        if (!isVisible() || button != 0) {
            return;
        }

        if (mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height) {
            if (setting.isMethodButton) {
                setting.runMethod();
            } else if (isHovered(mouseX, mouseY)) {
                setting.toggle();
            }
        }
    }

    @Override
    public boolean isVisible() {
        return setting.isVisible();
    }
}
