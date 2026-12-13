package org.figuramc.figura.mixin.host;

import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import org.figuramc.figura.utils.HostBody;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

// ★ host:setHandSwayScale (0.1.6.27 · SillyPlugin ItemInHandRendererMixin) — 1인칭 손 패스의 시선 지연 흔들림에 배율.
//   26.4 submitHandsWithItems 머리의 PoseStack.rotateDegrees 둘 = (viewXRot − xBob) × 0.1 · (viewYRot − yBob) × 0.1 (javap — 메서드 안 첫 두 호출).
//   코어 FirstPerson 파츠는 그 뒤(ordinal 1 AFTER · render/renderers/ItemInHandRendererMixin)에서 그려져 같이 따른다.
@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class HandSwayMixin {

    @ModifyArg(method = "submitHandsWithItems", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;rotateDegrees(Lcom/mojang/math/Axis;F)V", ordinal = 0), index = 1)
    private float figura$scaleSwayX(float degrees) {
        return degrees * HostBody.swayScale();
    }

    @ModifyArg(method = "submitHandsWithItems", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;rotateDegrees(Lcom/mojang/math/Axis;F)V", ordinal = 1), index = 1)
    private float figura$scaleSwayY(float degrees) {
        return degrees * HostBody.swayScale();
    }
}
