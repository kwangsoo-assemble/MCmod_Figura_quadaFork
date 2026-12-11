package org.figuramc.figura.mixin.gui;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.Minecraft;
import org.figuramc.figura.gui.FiguraHudLayers;
import org.figuramc.figura.model.HudLevel;
import org.joml.Matrix3x2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * HUD 부모 파츠 층 — 화면 뒤 자리(26.4 `Gui.extractRenderState`: 화면 → 저장 표시 → 토스트 → F3 → 미룬 자막)
 * 하네스 `projects/mc_repositories/design/26.4_I_HUD파츠층/brief.md`
 */
@Mixin(Gui.class)
public class GuiHudLevelMixin {

    @Inject(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;extractSavingIndicator(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V"))
    private void figura$beforeSaving(DeltaTracker d, boolean shouldRenderLevel, boolean resourcesLoaded, CallbackInfo ci) { upTo(HudLevel.TOOLTIP); }

    @Inject(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;extractDebugOverlay(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", shift = At.Shift.AFTER))
    private void figura$afterDebug(DeltaTracker d, boolean shouldRenderLevel, boolean resourcesLoaded, CallbackInfo ci) { upTo(HudLevel.DEBUG); }

    @Inject(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;extractDeferredSubtitles()V", shift = At.Shift.AFTER))
    private void figura$afterSubtitles(DeltaTracker d, boolean shouldRenderLevel, boolean resourcesLoaded, CallbackInfo ci) { upTo(HudLevel.SUBTITLES); }

    // 여기서는 GuiGraphicsExtractor 가 지역 변수라 바닐라 GUI 상태 · 단위 행렬로 넣는다(1.21.8 토스트 앞 자리와 같음)
    private static void upTo(HudLevel level) {
        Minecraft mc = Minecraft.getInstance();
        var window = mc.getWindow();
        FiguraHudLayers.upTo(mc.gameRenderer.gameRenderState().guiRenderState, new Matrix3x2f(), window.getGuiScaledWidth(), window.getGuiScaledHeight(), level);
    }
}
