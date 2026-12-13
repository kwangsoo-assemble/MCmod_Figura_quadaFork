package org.figuramc.figura.mixin.gui;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.state.gui.pip.GuiEntityRenderState;
import net.minecraft.client.renderer.state.gui.pip.PictureInPictureRenderState;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.figuramc.figura.ducks.GuiEntityRenderStateExtension;
import org.figuramc.figura.gui.FiguraGuiEntityRenderer;
import org.figuramc.figura.gui.FiguraHudPostEffect;
import org.figuramc.figura.model.rendering.EntityRenderMode;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(GuiRenderer.class)
public class GuiRendererMixin {
    @Shadow @Final
    private GuiRenderState renderState;

    @Shadow @Final
    private FeatureRenderDispatcher featureRenderDispatcher;

    @Unique
    FiguraGuiEntityRenderer figura$paperDollRenderer;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void initializePaperDollRenderer(GuiRenderState renderState, FeatureRenderDispatcher featureRenderDispatcher, List pictureInPictureRenderers, CallbackInfo ci) {
        figura$paperDollRenderer = new FiguraGuiEntityRenderer(Minecraft.getInstance().getEntityRenderDispatcher());
    }

    @Inject(method = "preparePictureInPictureState", at = @At("HEAD"), cancellable = true)
    private <T extends PictureInPictureRenderState> void renderPaperDoll(T pictureInPictureRenderState, int i, CallbackInfo ci) {
        if (pictureInPictureRenderState instanceof GuiEntityRenderStateExtension extension && (extension.getRenderMode() != null && extension.getRenderMode() == EntityRenderMode.PAPERDOLL)) {
            figura$paperDollRenderer.prepare((GuiEntityRenderState) pictureInPictureRenderState, this.renderState, featureRenderDispatcher, i);
            ci.cancel();
        }
    }


    @Inject(method = "close", at = @At(value = "INVOKE", target = "Ljava/util/Collection;forEach(Ljava/util/function/Consumer;)V", ordinal = 0, shift = At.Shift.AFTER))
    private void onClose(CallbackInfo ci) {
        figura$paperDollRenderer.close();
    }

    // HUD 후처리 층 — 26.4 draw 는 흐림 앞 칸을 main 에 그린 뒤 processBlurEffect 를 부르고 나머지를 그린다
    // 우리 체인 → (요청됐으면) 바닐라 흐림 차례 · 하네스 `projects/mc_repositories/design/아바타_26.4/plan.md` §2-2
    @WrapOperation(method = "draw", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;processBlurEffect()V"))
    private void figura$hudPostBeforeBlur(GameRenderer gameRenderer, Operation<Void> original) {
        if (FiguraHudPostEffect.beforeBlur())
            original.call(gameRenderer);
    }

    // 흐림 자리 뒤에 그릴 칸이 없으면 바닐라가 그 자리를 건너뛴다(draws 가 비었거나 모두 흐림 앞) — 그때는 끝에서 돌린다(뒤에 그린 것이 없으니 같은 자리)
    @Inject(method = "draw", at = @At("RETURN"))
    private void figura$hudPostAfterDraw(CallbackInfo ci) {
        FiguraHudPostEffect.afterDraw();
    }
}
