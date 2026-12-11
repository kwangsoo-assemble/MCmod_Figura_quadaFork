package org.figuramc.figura.mixin.compat;

import org.figuramc.figura.gui.FiguraHudLayers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * VanillaHUD 가 바닐라 HUD 요소의 그리기를 가로채 기록하기 시작하는 자리 — 그 요소의 HUD 파츠 층을 OneConfig 재그리기 뒤로 미룬다
 * (VanillaHUD 3.5.23 `render/HudCapture.begin(VanillaHud, int)` · 하네스 `design/26.4_K_VanillaHUD층/brief.md`)
 * VanillaHUD 가 없거나 자리가 바뀌면 {@code @Pseudo} · {@code require = 0} 라 조용히 빠지고 층은 지금 자리에 그려진다.
 */
@Pseudo
@Mixin(targets = "org.polyfrost.vanillahud.render.HudCapture")
public class VanillaHudCaptureMixin {
    @Inject(method = "begin", at = @At("HEAD"), remap = false, require = 0)
    private void figura$deferHudLevel(@Coerce Object hud, int part, CallbackInfo ci) {
        if (hud != null)
            FiguraHudLayers.deferVanillaHud(hud.getClass().getSimpleName());
    }
}
