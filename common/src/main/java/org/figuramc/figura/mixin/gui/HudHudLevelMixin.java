package org.figuramc.figura.mixin.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import org.figuramc.figura.gui.FiguraHudLayers;
import org.figuramc.figura.model.HudLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * HUD 부모 파츠 층 — 바닐라 HUD 묶음을 모으는 호출 «끝 직후» 마다 그 층을 넣는다(FiguraHudLayers)
 * 차례는 26.4 `Hud.extractRenderState` · `extractHotbarAndDecorations` 바이트코드 그대로 — 하네스 `projects/mc_repositories/design/26.4_I_HUD파츠층/brief.md`
 * ⚠ 바닐라가 건너뛰는 호출(F1 · 관전 등)은 그 자리가 안 불린다 — 다음 자리 · `extractRenderState` 끝에서 메운다
 */
@Mixin(Hud.class)
public class HudHudLevelMixin {

    @Inject(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;extractCameraOverlays(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", shift = At.Shift.AFTER))
    private void figura$afterCameraOverlays(GuiGraphicsExtractor g, CallbackInfo ci) { FiguraHudLayers.upTo(g, HudLevel.CAMERA_OVERLAY); }

    @Inject(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;extractCrosshair(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", shift = At.Shift.AFTER))
    private void figura$afterCrosshair(GuiGraphicsExtractor g, CallbackInfo ci) { FiguraHudLayers.upTo(g, HudLevel.CROSSHAIR); }

    // -- 핫바 묶음 안(26.4 — 하트 → 경험치 → 핫바 → 아이템 이름) -- //

    @Inject(method = "extractHotbarAndDecorations", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;extractVehicleHealth(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", shift = At.Shift.AFTER))
    private void figura$afterStatusBars(GuiGraphicsExtractor g, CallbackInfo ci) { FiguraHudLayers.upTo(g, HudLevel.STATUS_BARS); }

    @Inject(method = "extractHotbarAndDecorations", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/contextualbar/ContextualBar;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", shift = At.Shift.AFTER))
    private void figura$afterExperience(GuiGraphicsExtractor g, CallbackInfo ci) { FiguraHudLayers.upTo(g, HudLevel.EXPERIENCE); }

    @Inject(method = "extractHotbarAndDecorations", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;extractItemHotbar(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", shift = At.Shift.AFTER))
    private void figura$afterItemHotbar(GuiGraphicsExtractor g, CallbackInfo ci) { FiguraHudLayers.upTo(g, HudLevel.HOTBAR); }

    @Inject(method = "extractHotbarAndDecorations", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/spectator/SpectatorGui;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", shift = At.Shift.AFTER))
    private void figura$afterSpectatorHotbar(GuiGraphicsExtractor g, CallbackInfo ci) { FiguraHudLayers.upTo(g, HudLevel.HOTBAR); }

    @Inject(method = "extractHotbarAndDecorations", at = @At("RETURN"))
    private void figura$afterHotbarGroup(GuiGraphicsExtractor g, CallbackInfo ci) { FiguraHudLayers.upTo(g, HudLevel.ITEM_NAME); }

    // -- 나머지 HUD -- //

    @Inject(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;extractEffects(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", shift = At.Shift.AFTER))
    private void figura$afterEffects(GuiGraphicsExtractor g, CallbackInfo ci) { FiguraHudLayers.upTo(g, HudLevel.EFFECTS); }

    @Inject(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;extractBossOverlay(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", shift = At.Shift.AFTER))
    private void figura$afterBossBar(GuiGraphicsExtractor g, CallbackInfo ci) { FiguraHudLayers.upTo(g, HudLevel.BOSS_BAR); }

    @Inject(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;extractSleepOverlay(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", shift = At.Shift.AFTER))
    private void figura$afterSleep(GuiGraphicsExtractor g, CallbackInfo ci) { FiguraHudLayers.upTo(g, HudLevel.SLEEP); }

    @Inject(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;extractScoreboardSidebar(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", shift = At.Shift.AFTER))
    private void figura$afterScoreboard(GuiGraphicsExtractor g, CallbackInfo ci) { FiguraHudLayers.upTo(g, HudLevel.SCOREBOARD); }

    @Inject(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;extractOverlayMessage(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", shift = At.Shift.AFTER))
    private void figura$afterActionbar(GuiGraphicsExtractor g, CallbackInfo ci) { FiguraHudLayers.upTo(g, HudLevel.ACTIONBAR); }

    @Inject(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;extractTitle(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", shift = At.Shift.AFTER))
    private void figura$afterTitle(GuiGraphicsExtractor g, CallbackInfo ci) { FiguraHudLayers.upTo(g, HudLevel.TITLE); }

    @Inject(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;extractChat(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", shift = At.Shift.AFTER))
    private void figura$afterChat(GuiGraphicsExtractor g, CallbackInfo ci) { FiguraHudLayers.upTo(g, HudLevel.CHAT); }

    @Inject(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/PlayerTabOverlay;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", shift = At.Shift.AFTER))
    private void figura$afterPlayerList(GuiGraphicsExtractor g, CallbackInfo ci) { FiguraHudLayers.upTo(g, HudLevel.PLAYER_LIST); }

    // extractRenderState 끝 — HUD 층을 다 메운다(F1 이면 이 사이 호출이 대부분 건너뛰어진다)
    @Inject(method = "extractRenderState", at = @At("RETURN"))
    private void figura$afterHud(GuiGraphicsExtractor g, CallbackInfo ci) { FiguraHudLayers.upTo(g, HudLevel.LAST_HUD); }
}
