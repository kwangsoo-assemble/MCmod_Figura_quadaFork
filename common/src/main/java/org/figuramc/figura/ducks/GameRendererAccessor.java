package org.figuramc.figura.ducks;

import net.minecraft.client.Camera;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.Projection;

public interface GameRendererAccessor {
    double figura$getFov(Camera camera, float tickDelta, boolean changingFov);

    GuiRenderer figura$getGuiRenderer();

    // 26.4 — 1인칭 손 패스 투영(render3dHud 가 손 패스 바로 앞에 세운다)
    Projection figura$getHudProjection();
}
