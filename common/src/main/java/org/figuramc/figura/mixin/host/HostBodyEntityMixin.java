package org.figuramc.figura.mixin.host;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import org.figuramc.figura.avatar.AvatarManager;
import org.figuramc.figura.lua.api.HostAPI;
import org.figuramc.figura.utils.HostBody;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// ★ 몸 상태 (0.1.6.27 · SillyPlugin EntityMixin · SprintParticleMixin 을 코어로 · 26.4 javap 로 자리 확인)
//   노클립 — Entity.move 의 noPhysics 읽기 · 밀림 끔 — push(Entity) HEAD · 중력 — isNoGravity RETURN · 달리기 먼지 — canSpawnSprintParticle RETURN
//   중력은 엔티티 값(setNoGravity)을 바꾸지 않고 읽기를 덮는다 — 호스트 아바타가 내려가면 저절로 바닐라다.
@Mixin(Entity.class)
public abstract class HostBodyEntityMixin {

    @WrapOperation(method = "move", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/Entity;noPhysics:Z", opcode = Opcodes.GETFIELD))
    private boolean figura$noclipMove(Entity instance, Operation<Boolean> original) {
        return original.call(instance) || HostBody.shouldNoclip(instance);
    }

    // 내 몸이 밀거나 밀리는 쪽이면 끊는다(LivingEntity.pushEntities → other.push(나) 도 이리로 온다)
    @Inject(method = "push(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void figura$noEntityPush(Entity other, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        // host:setPushable(false) — 보는 모든 클라에서 그 사람이 끼면 끊는다(0.1.6.34)
        if (HostBody.muted(HostBody.NO_PUSH, self) || HostBody.muted(HostBody.NO_PUSH, other)) {
            ci.cancel();
            return;
        }
        if (!HostBody.isLocalPlayer(self) && !HostBody.isLocalPlayer(other))
            return;
        HostAPI host = HostBody.host();
        if (host != null && !host.entityCollisions)
            ci.cancel();
    }

    @ModifyReturnValue(method = "isNoGravity", at = @At("RETURN"))
    private boolean figura$hostGravity(boolean original) {
        if (!HostBody.isLocalPlayer((Entity) (Object) this))
            return original;
        HostAPI host = HostBody.host();
        if (host == null || host.gravity == null)
            return original;
        return !host.gravity;
    }

    // 보는 클라가 엔티티마다 따로 뿌린다 — 참일 때만 표를 본다(달리지 않는 대부분의 틱은 조회 없이 지나간다)
    @ModifyReturnValue(method = "canSpawnSprintParticle", at = @At("RETURN"))
    private boolean figura$hideSprintParticle(boolean original) {
        if (!original || HostBody.NO_SPRINT_PARTICLES.isEmpty() || AvatarManager.panic)
            return original;
        Entity self = (Entity) (Object) this;
        if (self.level() == null || !self.level().isClientSide())
            return original;
        return !HostBody.NO_SPRINT_PARTICLES.contains(self.getUUID());
    }
}
