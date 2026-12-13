package org.figuramc.figura.mixin.host;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Camera;
import org.figuramc.figura.utils.HostBody;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// ★ host:setFovEffectScale (0.1.6.32 · 하네스 M91 S3) — 설정 «시야각 효과» 값에 배율을 곱한다.
//   tickFov(속도 · 활 · 날기 · 망원경)와 modifyFovBasedOnDeathOrFluid(죽음 줌 · 물 · 용암)가 둘 다 그 값을 한 번씩 읽는다.
@Mixin(Camera.class)
public abstract class FovEffectCameraMixin {

    @ModifyExpressionValue(method = {"tickFov", "modifyFovBasedOnDeathOrFluid"}, at = @At(value = "INVOKE", target = "Ljava/lang/Double;floatValue()F"))
    private float figura$scaleFovEffect(float effectScale) {
        return effectScale * HostBody.fovEffectScale();
    }
}
