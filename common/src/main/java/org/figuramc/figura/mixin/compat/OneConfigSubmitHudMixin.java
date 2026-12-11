package org.figuramc.figura.mixin.compat;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.figuramc.figura.gui.FiguraHudLayers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * OneConfig 가 HUD(VanillaHUD 요소 포함)를 바닐라 HUD 뒤에 다시 그린 직후 — 미룬 HUD 파츠 층을 넣는다
 * (OneConfig 1.11.2 `internal/OneConfig.submitHud` · Compose 녹화를 한 번에 재생해 요소별 자리는 없다)
 * 못 걸리면 미룬 층은 TOOLTIP 자리에서 들어간다(FiguraHudLayers.upTo).
 */
@Pseudo
@Mixin(targets = "org.polyfrost.oneconfig.internal.OneConfig")
public class OneConfigSubmitHudMixin {
    @Inject(method = "submitHud", at = @At("RETURN"), remap = false, require = 0)
    private static void figura$releaseHudLevels(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        FiguraHudLayers.release(graphics);
    }
}
