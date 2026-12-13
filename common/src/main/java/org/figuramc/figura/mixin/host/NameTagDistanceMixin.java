package org.figuramc.figura.mixin.host;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import org.figuramc.figura.utils.HostBody;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

// ★ host:setNameTagDistance (0.1.6.33 · 하네스 M91 S4) — 이름표 · 아래 줄(점수판)이 보이는 거리를 아바타가 정한다.
//   보는 모든 클라에서 · 0 이면 둘 다 안 보인다(Figura 이름표 편집 권한 · 설정과 상관없이).
//   바닐라는 두 속성 값(name_tag_distance · below_name_distance)을 EntityRenderer.extractNameTags 에 넘긴다 — 그 두 인자를 바꾼다.
@Mixin(LivingEntityRenderer.class)
public abstract class NameTagDistanceMixin {

    private static final String FIGURA$EXTRACT = "extractNameTags(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;F)V";
    private static final String FIGURA$SUPER = "Lnet/minecraft/client/renderer/entity/EntityRenderer;extractNameTags(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;FDD)V";

    @ModifyArg(method = FIGURA$EXTRACT, at = @At(value = "INVOKE", target = FIGURA$SUPER), index = 3)
    private double figura$nameTagDistance(double distance, @Local(argsOnly = true) LivingEntity entity) {
        return HostBody.nameTagDistance(entity, 0, distance);
    }

    @ModifyArg(method = FIGURA$EXTRACT, at = @At(value = "INVOKE", target = FIGURA$SUPER), index = 4)
    private double figura$belowNameDistance(double distance, @Local(argsOnly = true) LivingEntity entity) {
        return HostBody.nameTagDistance(entity, 1, distance);
    }
}
