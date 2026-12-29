package org.figuramc.figura.gui.widgets;

import net.minecraft.client.gui.GuiPipeline;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.figuramc.figura.FiguraMod;
import org.figuramc.figura.gui.screens.AvatarScreen;
import org.figuramc.figura.model.rendering.EntityRenderMode;
import org.figuramc.figura.utils.FiguraIdentifier;
import org.figuramc.figura.utils.FiguraText;
import org.figuramc.figura.utils.ui.UIHelper;
import org.joml.Matrix3x2fStack;
import org.joml.Vector3f;

public class EntityPreview extends AbstractContainerElement {

    public static final Identifier UNKNOWN = FiguraIdentifier.of("textures/gui/unknown_entity.png");
    // 창틀(가운데가 뚫린 128x128)과 바둑판 한 칸(16x16) — 아바타는 둘 사이에 그린다
    public static final Identifier WINDOW = FiguraIdentifier.of("textures/gui/avatar_window.png");
    public static final Identifier WINDOW_BACKGROUND = FiguraIdentifier.of("textures/gui/avatar_window_bg.png");

    // 창틀 안쪽(바둑판이 보이는 곳)까지의 두께
    private static final int INSET_LEFT = 6, INSET_TOP = 13, INSET_RIGHT = 10, INSET_BOTTOM = 11;

    // properties
    private LivingEntity entity;
    private final float pitch, yaw, scale;
    private SwitchButton button;

    // transformation data

    // rot
    private boolean isRotating = false;
    private float anchorX = 0f, anchorY = 0f;
    private float anchorAngleX = 0f, anchorAngleY = 0f;
    private float angleX, angleY;

    // scale
    private float scaledValue = 0f, scaledPrecise = 0f;
    private static final float SCALE_FACTOR = 1.1F;

    // pos
    private boolean isDragging = false;
    private int modelX, modelY;
    private float dragDeltaX, dragDeltaY;
    private float dragAnchorX, dragAnchorY;

    public EntityPreview(int x, int y, int width, int height, float scale, float pitch, float yaw, LivingEntity entity, Screen parentScreen) {
        super(x, y, width, height);

        this.scale = scale;
        this.pitch = pitch;
        this.yaw = yaw;
        this.entity = entity;

        modelX = width / 2;
        modelY = height / 2;
        angleX = pitch;
        angleY = yaw;

        // button
        children.add(button = new SwitchButton(
                x + INSET_LEFT, y + INSET_TOP, 16, 16,
                0, 0, 16,
                FiguraIdentifier.of("textures/gui/expand.png"),
                48, 32,
                FiguraText.of("gui.expand"),
                bx -> {
                    if (button.isToggled()) {
                        Minecraft.getInstance().gui.setScreen(new AvatarScreen(scale, pitch, yaw, this.entity, parentScreen));
                    } else {
                        Minecraft.getInstance().gui.setScreen(parentScreen);
                    }
                }));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui) {
        int mouseX = gui.mouseX();
        int mouseY = gui.mouseY();
        float delta = gui.partialTicks();
        if (!this.isVisible())
            return;

        int x = getX();
        int y = getY();
        int width = getWidth();
        int height = getHeight();

        boolean window = !button.isToggled();

        // scissors
        if (window) {
            gui.enableScissor(x + INSET_LEFT, y + INSET_TOP, x + width - INSET_RIGHT, y + height - INSET_BOTTOM);
            for (int ty = y + INSET_TOP; ty < y + height - INSET_BOTTOM; ty += 16)
                for (int tx = x + INSET_LEFT; tx < x + width - INSET_RIGHT; tx += 16)
                    gui.blit(GuiPipeline.TEXTURED, WINDOW_BACKGROUND, tx, ty, 0f, 0f, 16, 16, 16, 16, 16, 16);
        } else {
            gui.enableScissor(x + 1, y + 1, x + width - 1, y + height - 1);
        }

        // render entity
        Matrix3x2fStack pose = gui.pose();
        if (entity != null) {
            pose.pushMatrix();
            scaledValue = Mth.lerp((float) (1f - Math.pow(0.5f, delta)), scaledValue, scaledPrecise);
            UIHelper.drawEntity(x + modelX, y + modelY, scale + scaledValue, angleX, angleY, entity, gui, new Vector3f(), EntityRenderMode.FIGURA_GUI, x, y, x+width, y+height);
            pose.popMatrix();
        } else {
            // draw
            int s = Math.min(width, height) * 2 / 3;
            UIHelper.enableBlend();
            gui.blit(GuiPipeline.TEXTURED, UNKNOWN, x + (width - s) / 2, y + (height - s) / 2, 0f, 64 * ((int) (FiguraMod.ticks / 3f) % 8), s, s,64, 64, 64, 512);
        }

        gui.disableScissor();

        // 창틀은 아바타 위 층 — 키운 아바타가 제목 줄 · 스크롤 막대 뒤로 들어간다
        if (window) {
            gui.nextStratum();
            renderWindow(gui, x, y, width, height);
        }

        super.extractRenderState(gui);
    }

    // 제목 · 단추 · 스크롤 막대는 원래 픽셀 크기로 두고 사이의 곧은 부분만 늘인다(통째로 늘이면 선 굵기가 들쭉날쭉해진다)
    private static void renderWindow(GuiGraphicsExtractor gui, int x, int y, int width, int height) {
        int title = Math.clamp(width - 26, 6, 54);

        // top
        windowPart(gui, x, y, title, 13, 0, 0, title, 13);
        windowPart(gui, x + title, y, width - title - 26, 13, 60, 0, 1, 13);
        windowPart(gui, x + width - 26, y, 26, 13, 102, 0, 26, 13);

        // left
        windowPart(gui, x, y + 13, 6, height - 25, 0, 60, 6, 1);

        // right
        windowPart(gui, x + width - 10, y + 13, 10, height - 25, 118, 60, 10, 1);
        if (height >= 57) {
            windowPart(gui, x + width - 10, y + 13, 10, 25, 118, 13, 10, 25);
            windowPart(gui, x + width - 10, y + height - 19, 10, 7, 118, 109, 10, 7);
        }

        // bottom
        windowPart(gui, x, y + height - 12, 28, 12, 0, 116, 28, 12);
        windowPart(gui, x + 28, y + height - 12, width - 44, 12, 60, 116, 1, 12);
        windowPart(gui, x + width - 16, y + height - 12, 16, 12, 112, 116, 16, 12);
    }

    private static void windowPart(GuiGraphicsExtractor gui, int x, int y, int width, int height, int u, int v, int regionWidth, int regionHeight) {
        if (width > 0 && height > 0)
            gui.blit(GuiPipeline.TEXTURED, WINDOW, x, y, u, v, width, height, regionWidth, regionHeight, 128, 128);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent mouseButtonEvent, boolean bl) {
        double mouseX = mouseButtonEvent.x();
        double mouseY = mouseButtonEvent.y();
        int button = mouseButtonEvent.button();

        if (!this.isVisible() || !this.isMouseOver(mouseX, mouseY))
            return false;

        if (super.mouseClicked(mouseButtonEvent, bl))
            return true;

        switch (button) {
            // left click - rotate
            case InputConstants.MOUSE_BUTTON_LEFT -> {
                // set anchor rotation

                // get starter mouse pos
                anchorX = (float) mouseX;
                anchorY = (float) mouseY;

                // get starter rotation angles
                anchorAngleX = angleX;
                anchorAngleY = angleY;

                isRotating = true;
                return true;
            }

            // right click - move
            case InputConstants.MOUSE_BUTTON_RIGHT -> {
                // get starter mouse pos
                dragDeltaX = (float) mouseX;
                dragDeltaY = (float) mouseY;

                // also get start node pos
                dragAnchorX = modelX;
                dragAnchorY = modelY;

                isDragging = true;
                return true;
            }

            // middle click - reset pos
            case InputConstants.MOUSE_BUTTON_MIDDLE -> {
                isRotating = false;
                isDragging = false;
                anchorX = 0f;
                anchorY = 0f;
                anchorAngleX = 0f;
                anchorAngleY = 0f;
                angleX = pitch;
                angleY = yaw;
                scaledValue = 0f;
                scaledPrecise = 0f;
                modelX = getWidth() / 2;
                modelY = getHeight() / 2;
                return true;
            }
        }

        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent mouseButtonEvent) {
        int button = mouseButtonEvent.button();
        // left click - stop rotating
        if (button == InputConstants.MOUSE_BUTTON_LEFT) {
            isRotating = false;
            return true;
        }

        // right click - stop dragging
        else if (button == InputConstants.MOUSE_BUTTON_RIGHT) {
            isDragging = false;
            return true;
        }

        return super.mouseReleased(mouseButtonEvent);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent mouseButtonEvent, double deltaX, double deltaY) {
        double mouseX = mouseButtonEvent.x();
        double mouseY = mouseButtonEvent.y();
        // left click - rotate
        if (isRotating) {
            // get starter rotation angle then get hot much is moved and divided by a slow factor
            // as of 1.21.6 gui scale is an int, this must be a float or else it may be Nan and that is a big nono
            angleX = (float) (anchorAngleX + (anchorY - mouseY) / (3d / Minecraft.getInstance().getWindow().getGuiScale()));
            angleY = (float) (anchorAngleY - (anchorX - mouseX) / (3d / Minecraft.getInstance().getWindow().getGuiScale()));

            // cap to 360, so we don't get extremely high unnecessary rotation values
            if (angleX >= 360 || angleX <= -360) {
                anchorY = (float) mouseY;
                anchorAngleX = 0;
                angleX = 0;
            }
            if (angleY >= 360 || angleY <= -360) {
                anchorX = (float) mouseX;
                anchorAngleY = 0;
                angleY = 0;
            }

            return true;
        }

        // right click - move
        else if (isDragging) {
            // get how much it should move
            // get actual pos of the mouse, then subtract starter X,Y
            float x = (float) (mouseX - dragDeltaX);
            float y = (float) (mouseY - dragDeltaY);

            // move it
            modelX = (int) (dragAnchorX + x);
            modelY = (int) (dragAnchorY + y);

            return true;
        }

        return super.mouseDragged(mouseButtonEvent, deltaX, deltaY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount, double d) {
        if (!this.isVisible())
            return false;

        if (super.mouseScrolled(mouseX, mouseY, amount, d))
            return true;

        // scroll - scale

        // set scale direction
        float scaleDir = ((amount+d) > 0) ? SCALE_FACTOR : 1 / SCALE_FACTOR;

        // determine scale
        scaledPrecise = ((scale + scaledPrecise) * scaleDir) - scale;

        return true;
    }

    public void setEntity(LivingEntity entity) {
        this.entity = entity;
    }

    public void setToggled(boolean toggled) {
        this.button.setToggled(toggled);
        this.button.setX(getX() + (toggled ? 4 : INSET_LEFT));
        this.button.setY(getY() + (toggled ? 4 : INSET_TOP));
        this.button.setTooltip(toggled ? FiguraText.of("gui.minimise") : FiguraText.of("gui.expand"));
    }
}
