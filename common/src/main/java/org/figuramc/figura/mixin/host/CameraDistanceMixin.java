package org.figuramc.figura.mixin.host;

import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.figuramc.figura.utils.HostBody;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

// ★ host:setAttributeOverride("camera_distance", n) (0.1.6.33 · 하네스 M91 S4) — 3인칭 거리를 그 값으로.
//   바닐라는 «내 거리 · 탈것 거리 중 큰 것» 이라 탑승 중에는 줄일 수 없다 — 덮개가 있으면 탈것 값을 건너뛴다.
//   벽에 막혀 당겨지는 것(getMaxZoom)은 그대로 · 몸 크기(scale) 곱도 바닐라처럼.
@Mixin(Camera.class)
public abstract class CameraDistanceMixin {

    @Shadow private Entity entity;

    @ModifyArg(method = "alignWithEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"))
    private float figura$cameraDistance(float distance) {
        if (!(this.entity instanceof LivingEntity living))
            return distance;
        Double value = HostBody.attributeOverride(living, Attributes.CAMERA_DISTANCE);
        return value == null ? distance : (float) (living.getScale() * value);
    }
}
