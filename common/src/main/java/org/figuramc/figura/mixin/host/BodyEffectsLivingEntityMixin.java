package org.figuramc.figura.mixin.host;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.figuramc.figura.utils.HostBody;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// ★ host:setWaterEffects · host:setStepSounds (0.1.6.32) — 익사 거품(엔티티 이벤트 67) · 착지 소리
@Mixin(LivingEntity.class)
public abstract class BodyEffectsLivingEntityMixin {

    @Inject(method = "makeDrownParticles", at = @At("HEAD"), cancellable = true)
    private void figura$noDrownBubbles(CallbackInfo ci) {
        if (HostBody.muted(HostBody.NO_WATER_EFFECTS, (Entity) (Object) this))
            ci.cancel();
    }

    @Inject(method = "playBlockFallSound", at = @At("HEAD"), cancellable = true)
    private void figura$noFallSound(CallbackInfo ci) {
        if (HostBody.muted(HostBody.NO_STEP_SOUNDS, (Entity) (Object) this))
            ci.cancel();
    }
}
