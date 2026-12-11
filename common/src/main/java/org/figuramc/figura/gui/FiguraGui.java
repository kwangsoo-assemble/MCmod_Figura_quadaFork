package org.figuramc.figura.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import org.figuramc.figura.FiguraMod;
import org.figuramc.figura.avatar.Avatar;
import org.figuramc.figura.avatar.AvatarManager;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

public class FiguraGui {

    public static void onRender(GuiGraphicsExtractor guiGraphics, float tickDelta, CallbackInfo ci) {
        onRender(guiGraphics, tickDelta, ci, true);
    }

    public static void onRender(GuiGraphicsExtractor guiGraphics, float tickDelta, CallbackInfo ci, boolean renderOverlays) {
        if (AvatarManager.panic)
            return;

        FiguraMod.pushProfiler(FiguraMod.MOD_ID);

        FiguraMod.pushProfiler("popupMenu");
        PopupMenu.render(guiGraphics);
        FiguraMod.popProfiler();

        Entity entity = Minecraft.getInstance().getCameraEntity();
        Avatar avatar = entity == null ? null : AvatarManager.getAvatar(entity);

        // hud parent type — 층마다 그림 속 그림으로 넣는다(FiguraHudLayers) · 여기는 BOTTOM
        FiguraHudLayers.begin(guiGraphics, avatar, entity, tickDelta);

        if (avatar != null) {
            if (avatar.luaRuntime != null && !avatar.luaRuntime.renderer.renderHUD) {
                // 바닐라 HUD 를 건너뛰니 HUD 층은 여기서 다 넣는다(파츠는 지금처럼 보인다)
                FiguraHudLayers.upTo(guiGraphics, org.figuramc.figura.model.HudLevel.LAST_HUD);
                if (renderOverlays)
                    renderOverlays(guiGraphics);

                ci.cancel();
            }
        }

        FiguraMod.popProfiler();
    }

    public static void renderOverlays(GuiGraphicsExtractor guiGraphics) {
        FiguraMod.pushProfiler(FiguraMod.MOD_ID);
        FiguraMod.pushProfiler("paperdoll");
        PaperDoll.render(guiGraphics, false);
        FiguraMod.popPushProfiler("actionWheel");
        ActionWheel.render(guiGraphics);
        FiguraMod.popProfiler(2);
    }
}