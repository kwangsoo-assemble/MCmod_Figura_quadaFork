package org.figuramc.figura.mixin.host;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.figuramc.figura.lua.api.HostAPI;
import org.figuramc.figura.utils.HostBody;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// ★ 노클립 (0.1.6.27 · SillyPlugin PlayerMixin) — Player.tick 머리의 «noPhysics = isSpectator()» 와 «관전이면 땅에서 뗌» 둘 다
@Mixin(Player.class)
public abstract class HostBodyPlayerMixin {

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;isSpectator()Z"))
    private boolean figura$noclipTick(Player instance, Operation<Boolean> original) {
        return original.call(instance) || HostBody.shouldNoclip(instance);
    }

    // ★ host:setGlideAllowed(false) (0.1.6.30 · M91 S1) — 겉날개 펴기는 LocalPlayer.aiStep 이 이 메서드를 부르고
    //   참이면 START_FALL_FLYING 을 보낸다. 서버도 같은 메서드를 돌리므로 내 클라의 내 몸에서만 막는다(막으면 패킷도 안 나간다).
    @Inject(method = "tryToStartFallFlying", at = @At("HEAD"), cancellable = true)
    private void figura$blockGlideStart(CallbackInfoReturnable<Boolean> cir) {
        Player self = (Player) (Object) this;
        if (!(self instanceof LocalPlayer local) || !HostBody.isLocalPlayer(self))
            return;
        HostAPI host = HostBody.controlHost(local);
        if (host != null && !host.glideAllowed)
            cir.setReturnValue(false);
    }

    // ★ host:setForcedProne(true) (0.1.6.34 · M91 S5) — 내 클라의 내 몸 자세를 SWIMMING 으로(땅 = 기어가기 · 물 = 수영).
    //   서버는 자세를 따로 셈한다 — 남 화면은 CH _pose_force(set_entity_pose 고정)가 맞춘다.
    @Inject(method = "updatePlayerPose", at = @At("HEAD"), cancellable = true)
    private void figura$forcedPronePose(CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (!HostBody.forcedProne(self))
            return;
        self.setPose(Pose.SWIMMING);
        ci.cancel();
    }

    // 물속에서는 달리지 않아도 수영 상태로 — 물 밖에서는 바닐라(수영 아님 + SWIMMING 자세 = 기어가기)
    @Inject(method = "updateSwimming", at = @At("HEAD"), cancellable = true)
    private void figura$forcedProneSwim(CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (!self.isInWater() || !HostBody.forcedProne(self))
            return;
        self.setSwimming(true);
        ci.cancel();
    }
}
