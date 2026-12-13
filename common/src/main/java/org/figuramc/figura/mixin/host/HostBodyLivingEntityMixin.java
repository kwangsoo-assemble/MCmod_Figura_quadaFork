package org.figuramc.figura.mixin.host;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import org.figuramc.figura.avatar.AvatarManager;
import org.figuramc.figura.lua.api.HostAPI;
import org.figuramc.figura.math.vector.FiguraVec2;
import org.figuramc.figura.utils.HostBody;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// ★ 마찰 · 충돌 상자 (0.1.6.27 · SillyPlugin setFriction · PlayerDimensionsMixin · MobDimensionsMixin 을 코어로)
//   충돌 상자: 26.x 의 LivingEntity.getDimensions 는 final 이고 플레이어(Avatar.getDefaultDimensions)도 몹도 여기를 지난다 —
//   SillyPlugin 은 플레이어 · 몹을 두 믹스인으로 갈랐지만 한 자리로 합쳤다(눈높이는 바닐라 · 잠자는 자세는 그대로 · 클라 표시 전용).
@Mixin(LivingEntity.class)
public abstract class HostBodyLivingEntityMixin {

    @ModifyReturnValue(method = "shouldDiscardFriction", at = @At("RETURN"))
    private boolean figura$hostFriction(boolean original) {
        if (!HostBody.isLocalPlayer((Entity) (Object) this))
            return original;
        HostAPI host = HostBody.host();
        if (host == null || host.friction == null)
            return original;
        return !host.friction;
    }

    @Inject(method = "getDimensions", at = @At("RETURN"), cancellable = true)
    private void figura$scaleBoundingBox(Pose pose, CallbackInfoReturnable<EntityDimensions> cir) {
        if (HostBody.BOX_SCALES.isEmpty() || pose == Pose.SLEEPING || AvatarManager.panic)
            return;
        LivingEntity self = (LivingEntity) (Object) this;
        // 통합 서버(싱글) 스레드의 서버측 엔티티에도 걸린다 — 클라 쪽만
        if (self.level() == null || !self.level().isClientSide())
            return;
        FiguraVec2 scale = HostBody.BOX_SCALES.get(self.getUUID());
        if (scale == null)
            return;
        EntityDimensions base = cir.getReturnValue();
        cir.setReturnValue(base.scale((float) scale.x, (float) scale.y).withEyeHeight(base.eyeHeight()));
    }
}
