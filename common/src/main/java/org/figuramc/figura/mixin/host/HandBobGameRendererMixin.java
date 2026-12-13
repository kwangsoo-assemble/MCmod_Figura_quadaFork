package org.figuramc.figura.mixin.host;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.figuramc.figura.utils.HostBody;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// ★ host:setHandBobScale (0.1.6.27 · SillyPlugin GameRendererMixin) — 걸음 흔들림 진폭에 배율.
//   26.4 bobView 는 진폭을 CameraEntityRenderState.bob 필드에서 읽는다(1.21.8 은 lerp(oBob, bob)) — 이동 · Z 회전 · X 회전이 모두 그 하나에 비례한다.
//   호출 자리가 아니라 메서드 안에서 바꾼다 — 손 패스를 누가 그리든 같은 배율 · 카메라 쪽 호출(renderLevel)만 아래 감싸기로 뺀다.
@Mixin(GameRenderer.class)
public abstract class HandBobGameRendererMixin {

    @ModifyExpressionValue(method = "bobView", at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/state/level/CameraEntityRenderState;bob:F", opcode = Opcodes.GETFIELD))
    private float figura$scaleHandBob(float bob) {
        if (HostBody.cameraPass)
            return bob * HostBody.cameraBobScale();
        return bob * HostBody.bobScale();
    }

    // host:setHurtShakeScale (0.1.6.32) — 피격 기울기 세기. 손 패스 · 카메라 패스가 같은 bobHurt 를 부르므로 둘 다 같은 값이다
    @ModifyExpressionValue(method = "bobHurt", at = @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/state/OptionsRenderState;damageTiltStrength:D", opcode = Opcodes.GETFIELD))
    private double figura$scaleHurtShake(double strength) {
        return strength * HostBody.hurtShakeScale();
    }

    // 카메라(월드 투영) 흔들림은 손 배율 대신 카메라 배율(host:setCameraBobScale · 0.1.6.32)
    @WrapOperation(method = "renderLevel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GameRenderer;bobView(Lnet/minecraft/client/renderer/state/level/CameraRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;)V"))
    private void figura$cameraBob(GameRenderer instance, CameraRenderState cameraState, PoseStack poseStack, Operation<Void> original) {
        HostBody.cameraPass = true;
        try {
            original.call(instance, cameraState, poseStack);
        } finally {
            HostBody.cameraPass = false;
        }
    }
}
