package org.figuramc.figura.gui.widgets;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import org.figuramc.figura.gui.widgets.lists.AbstractList;
import org.figuramc.figura.utils.TextUtils;
import org.figuramc.figura.utils.ui.UIHelper;

public class ContainerButton extends SwitchButton {

    // 접었을 때 글씨 · 폴더 그림 색 — 어두운 회색은 버튼 바탕에 묻힌다
    private static final int CLOSED_COLOR = 0xC6C6C6;

    private final AbstractList parent;

    public ContainerButton(AbstractList parent, int x, int y, int width, int height, Component text, Component tooltip, OnPress pressAction) {
        super(x, y, width, height, text, tooltip, pressAction);
        this.parent = parent;
    }

    @Override
    protected void renderText(GuiGraphicsExtractor gui, float delta) {
        // variables
        Font font = Minecraft.getInstance().font;
        int color = UIHelper.adjustColor(getTextColor());
        Component arrow = this.toggled ? UIHelper.DOWN_ARROW : UIHelper.UP_ARROW;
        int arrowWidth = font.width(arrow);
        Component message = TextUtils.trimToWidthEllipsis(font, getMessage(), this.getWidth() - arrowWidth - 12, TextUtils.ELLIPSIS.copy().withStyle(getMessage().getStyle()));

        // draw text
        gui.text(
                font, message,
                this.getX() + arrowWidth + 8, (int) (this.getY() + this.getHeight() / 2f - font.lineHeight / 2f) + 1,
                color
        );

        // draw arrow
        gui.text(
                font, arrow,
                this.getX() + 5, (int) (this.getY() + this.getHeight() / 2f - font.lineHeight / 2f),
                color
        );

        // tooltip
        if (message != getMessage())
            this.setTooltip(getMessage());
    }

    @Override
    public boolean isMouseOver(double mouseX, double mouseY) {
        return this.parent.isInsideScissors(mouseX, mouseY) && super.isMouseOver(mouseX, mouseY);
    }

    @Override
    protected int getTextColor() {
        return !this.isToggled() ? CLOSED_COLOR : super.getTextColor();
    }
}
