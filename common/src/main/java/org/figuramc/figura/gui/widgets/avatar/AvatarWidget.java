package org.figuramc.figura.gui.widgets.avatar;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import org.figuramc.figura.avatar.AvatarManager;
import org.figuramc.figura.avatar.local.LocalAvatarFetcher;
import org.figuramc.figura.font.Emojis;
import org.figuramc.figura.gui.widgets.Button;
import org.figuramc.figura.gui.widgets.lists.AvatarList;
import org.figuramc.figura.utils.FiguraIdentifier;
import org.figuramc.figura.utils.FileTexture;
import org.figuramc.figura.utils.TextUtils;
import org.figuramc.figura.utils.ui.UIHelper;

public class AvatarWidget extends AbstractAvatarWidget {

    public static final Identifier MISSING_ICON = FiguraIdentifier.of("textures/gui/unknown_icon.png");

    private static final int HEIGHT = 30;

    public AvatarWidget(int depth, int width, LocalAvatarFetcher.AvatarPath avatar, AvatarList parent) {
        super(depth, width, HEIGHT, avatar, parent);

        AvatarWidget instance = this;
        Component description = Emojis.applyEmojis(Component.literal(avatar.getDescription()));
        this.button = new Button(getX() + indent(depth, width), getY(), width - indent(depth, width), HEIGHT, getName(), null, button -> parent.picker.pick(avatar)) {
            @Override
            public void extractContents(GuiGraphicsExtractor gui) {
                int mouseX = gui.mouseX();
                int mouseY = gui.mouseY();
                float delta = gui.partialTicks();
                super.extractContents(gui);

                // selected border
                if (instance.isSelectedEntry())
                    UIHelper.fillOutline(gui, getX(), getY(), getWidth(), getHeight(), 0xFFFFFFFF);
            }

            @Override
            protected void renderText(GuiGraphicsExtractor gui, float delta) {
                // variables
                Font font = Minecraft.getInstance().font;

                int width = this.getWidth() - 30;
                int x = getX() + 3;
                int y = getY() + (HEIGHT - 20) / 2;

                // icon
                FileTexture texture = avatar.getIcon();
                Identifier icon = texture == null ? MISSING_ICON : texture.getLocation();
                UIHelper.blit(gui, x, y, 20, 20, icon);

                // name
                Component parsedName = TextUtils.trimToWidthEllipsis(font, getMessage(), width, TextUtils.ELLIPSIS.copy().withStyle(getMessage().getStyle()));
                gui.text(font, parsedName, x + 23, y + 1, UIHelper.adjustColor(-1));

                // description
                Component parsedDescription = TextUtils.trimToWidthEllipsis(font, description, width, TextUtils.ELLIPSIS.copy().withStyle(description.getStyle()));
                gui.text(font, parsedDescription, x + 23, y + font.lineHeight + 2, UIHelper.adjustColor(TextColor.GRAY.getValue()));

                // tooltip
                if (parsedName != getMessage() || parsedDescription != description) {
                    Component tooltip = instance.getName();
                    if (!description.getString().isBlank())
                        tooltip = tooltip.copy().append("\n\n").append(description);
                    setTooltip(tooltip);
                }
            }

            @Override
            public boolean isMouseOver(double mouseX, double mouseY) {
                return parent.isInsideScissors(mouseX, mouseY) && super.isMouseOver(mouseX, mouseY);
            }

            @Override
            public void setHovered(boolean hovered) {
                if (!hovered && UIHelper.getContext() == context && context.isVisible())
                    hovered = true;

                super.setHovered(hovered);
            }
        };

        this.button.shouldHaveBackground(false);
        children.add(this.button);
    }
}
