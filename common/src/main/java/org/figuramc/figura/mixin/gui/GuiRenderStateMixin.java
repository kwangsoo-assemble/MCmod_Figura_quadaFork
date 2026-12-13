package org.figuramc.figura.mixin.gui;

import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.figuramc.figura.ducks.GuiRenderStateExtension;
import org.figuramc.figura.gui.FiguraHudPostEffect;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * HUD 후처리 층(FiguraHudPostEffect) — 바닐라 메뉴 흐림 표시(`firstStratumAfterBlur`)를 같이 쓴다
 * 26.4 `GuiRenderState`: 흐림 자리는 한 프레임에 하나(`blurBeforeThisStratum` 이 두 번째에 던진다) · `reset` 이 MAX 로 되돌린다
 */
@Mixin(GuiRenderState.class)
public abstract class GuiRenderStateMixin implements GuiRenderStateExtension {

    @Shadow @Final private List<?> strata;
    @Shadow private int firstStratumAfterBlur;

    @Shadow public abstract void nextStratum();

    @Override
    public boolean figura$blurAtNewStratum() {
        if (firstStratumAfterBlur != Integer.MAX_VALUE)
            return false;
        nextStratum();
        firstStratumAfterBlur = strata.size() - 1;
        return true;
    }

    @Override
    public void figura$moveBlurToNewStratum() {
        nextStratum();
        firstStratumAfterBlur = strata.size() - 1;
    }

    // 우리가 HUD 끝에 자리를 이미 정했으면 화면(ESC 등)의 흐림 요청은 «바닐라 흐림도 돌려라» 표시만 남긴다 — 자리는 우리 것(바로 앞 빈 층)
    @Inject(method = "blurBeforeThisStratum", at = @At("HEAD"), cancellable = true)
    private void figura$sharedBlurStratum(CallbackInfo ci) {
        if (FiguraHudPostEffect.takeVanillaBlur((GuiRenderState) (Object) this))
            ci.cancel();
    }

    @Inject(method = "reset", at = @At("TAIL"))
    private void figura$resetHudPost(CallbackInfo ci) {
        FiguraHudPostEffect.onReset((GuiRenderState) (Object) this);
    }
}
