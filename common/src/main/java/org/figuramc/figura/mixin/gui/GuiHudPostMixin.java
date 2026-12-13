package org.figuramc.figura.mixin.gui;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.figuramc.figura.gui.FiguraHudPostEffect;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * HUD 후처리 층 자리 — 26.4 `Gui.extractRenderState` 는 HUD → (오버레이 | 화면) → 저장 표시 → 토스트 → F3 → 자막 차례로 모은다
 * HUD 를 다 모은 직후(HUD 파츠 층 `PLAYER_LIST` 까지 들어간 뒤)에 흐림 자리를 둔다 = 화면(인벤토리 판 · 열린 채팅 · ESC 흐림) 밑
 * 하네스 `projects/mc_repositories/design/아바타_26.4/plan.md` §2-2
 */
@Mixin(Gui.class)
public class GuiHudPostMixin {

    @Shadow @Final private GuiRenderState guiRenderState;

    @Inject(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/Hud;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;)V", shift = At.Shift.AFTER))
    private void figura$markHudPost(DeltaTracker d, boolean shouldRenderLevel, boolean resourcesLoaded, CallbackInfo ci) {
        FiguraHudPostEffect.markAfterHud(guiRenderState);
    }
}
