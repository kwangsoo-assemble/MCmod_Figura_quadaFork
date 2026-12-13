package org.figuramc.figura.mixin.host;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import org.figuramc.figura.utils.HostBody;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// ★ host:setWaterEffects · host:setStepSounds (0.1.6.32 · 하네스 M91 S3) — 클라 세계에서 그 엔티티가 내는 것을 막는다.
//   Player.playStepSound 는 아래 메서드(헤엄 · 묻힌 걸음 · 겹친 걸음 · super)로만 소리를 내므로 Entity 쪽만 막으면 된다.
//   남의 몸 소리는 서버가 보낸다 — StepSoundPacketMixin 이 거른다.
//   ⚠ 발소리 엔진 모드(block_custom_rules)가 있으면 물 밖 걸음은 그 모드가 따로 낸다 — 여기서 못 막는다(그 모드가 표를 봐야 한다).
@Mixin(Entity.class)
public abstract class BodyEffectsEntityMixin {

    @Inject(method = "doWaterSplashEffect", at = @At("HEAD"), cancellable = true)
    private void figura$noSplash(CallbackInfo ci) {
        if (HostBody.muted(HostBody.NO_WATER_EFFECTS, (Entity) (Object) this))
            ci.cancel();
    }

    @Inject(method = "playStepSound", at = @At("HEAD"), cancellable = true)
    private void figura$noStep(BlockPos pos, BlockState state, CallbackInfo ci) {
        figura$cancelStep(ci);
    }

    @Inject(method = "playMuffledStepSound", at = @At("HEAD"), cancellable = true)
    private void figura$noMuffledStep(BlockState state, CallbackInfo ci) {
        figura$cancelStep(ci);
    }

    @Inject(method = "playCombinationStepSounds", at = @At("HEAD"), cancellable = true)
    private void figura$noCombinationStep(BlockState primary, BlockState secondary, CallbackInfo ci) {
        figura$cancelStep(ci);
    }

    @Inject(method = "waterSwimSound", at = @At("HEAD"), cancellable = true)
    private void figura$noSwimStep(CallbackInfo ci) {
        figura$cancelStep(ci);
    }

    @Inject(method = "playAmethystStepSound", at = @At("HEAD"), cancellable = true)
    private void figura$noAmethystStep(CallbackInfo ci) {
        figura$cancelStep(ci);
    }

    private void figura$cancelStep(CallbackInfo ci) {
        if (HostBody.muted(HostBody.NO_STEP_SOUNDS, (Entity) (Object) this))
            ci.cancel();
    }
}
