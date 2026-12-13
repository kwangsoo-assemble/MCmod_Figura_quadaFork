package org.figuramc.figura.mixin.host;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.figuramc.figura.lua.api.HostAPI;
import org.figuramc.figura.utils.HostBody;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// ★ 날기 허용 · 수영 막기 (0.1.6.27 · SillyPlugin LocalPlayerMixin · 26.4 javap 로 자리 확인 — aiStep 의 Abilities.mayfly 읽기 하나)
// ★ 입력 막기 · 웅크리기 강제 (0.1.6.30 · 하네스 M91 S1) — 키를 막지 않고 «이번 틱 입력» 을 덮는다
@Mixin(LocalPlayer.class)
public abstract class HostBodyLocalPlayerMixin {

    @WrapOperation(method = "aiStep", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/player/Abilities;mayfly:Z", opcode = Opcodes.GETFIELD))
    private boolean figura$hostMayFly(Abilities instance, Operation<Boolean> original) {
        boolean orig = original.call(instance);
        HostAPI host = HostBody.host();
        Boolean forced = host == null ? null : host.mayFly;
        if (forced == null) {
            // 덮개가 막 사라졌다(nil · 아바타 내려감 · 오류) — 허용 없이 나는 중이면 내린다(SillyPlugin cleanup 몫)
            if (HostBody.mayFlyWasForced) {
                HostBody.mayFlyWasForced = false;
                if (instance.flying && !instance.mayfly)
                    instance.flying = false;
            }
            return orig;
        }
        HostBody.mayFlyWasForced = forced;
        return forced;
    }

    // ── 입력 덮기 ──
    // 26.4 키 입력은 input.keyPresses(Input record) 한 통로다 — 내 몸 판정(웅크림 · 점프 · 달리기)도, 서버로 가는
    // ServerboundPlayerInputPacket 도 이 값을 읽는다. 그래서 여기서 덮으면 남 화면의 웅크림까지 함께 맞는다.
    // KeyboardInput.tick RETURN 이 아니라 aiStep 의 ClientInput.tick 뒤에 거는 까닭: 다른 모드가 input 을 갈아끼워도 잡힌다.
    // 자동 점프(makeJump)가 jump 를 되살리므로 그 뒤에도 한 번 더 덮는다.

    @Inject(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/ClientInput;tick()V", shift = At.Shift.AFTER))
    private void figura$filterInput(CallbackInfo ci) {
        figura$applyInputOverrides();
    }

    @Inject(method = "aiStep", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/ClientInput;makeJump()V", shift = At.Shift.AFTER))
    private void figura$filterAutoJump(CallbackInfo ci) {
        figura$applyInputOverrides();
    }

    @Unique
    private void figura$applyInputOverrides() {
        LocalPlayer self = (LocalPlayer) (Object) this;
        HostAPI host = HostBody.controlHost(self);
        if (host == null)
            return;
        ClientInput input = self.input;
        Input k = input.keyPresses;
        boolean move = host.movementAllowed;
        // 탈것에 탄 동안은 웅크리기 강제를 걸지 않는다 — 웅크리기가 하차 키다
        boolean shift = host.forcedSneak && !self.isPassenger() ? true : (host.sneakAllowed && k.shift());
        Input next = new Input(
                move && k.forward(), move && k.backward(), move && k.left(), move && k.right(),
                host.jumpAllowed && k.jump(), shift, host.sprintAllowed && k.sprint());
        if (!next.equals(k))
            input.keyPresses = next;
        if (!move)
            ((ClientInputAccessor) input).figura$setMoveVector(Vec2.ZERO);
    }

    // ★ host:setSwimAllowed(false) — 바닐라 수영 판정은 «달리기 + 물속» 이고 서버도 같은 판정을 돌린다.
    //   클라 자세만 막으면 남 화면 · 리플레이에는 수영으로 보인다 → 물속 달리기 자체를 막아 서버에 달리기를 안 보낸다.
    @Unique
    private boolean figura$swimBlocked() {
        HostAPI host = HostBody.host();
        return host != null && !host.swimAllowed;
    }

    // ★ host:setSprintAllowed(false) — 달리기 키만 지우면 앞키 두 번 누르기(sprintTriggerTime)로 달린다 → 시작 판정도 막는다
    @Unique
    private boolean figura$sprintBlocked() {
        HostAPI host = HostBody.controlHost((LocalPlayer) (Object) this);
        return host != null && !host.sprintAllowed;
    }

    @ModifyReturnValue(method = "canStartSprinting", at = @At("RETURN"))
    private boolean figura$blockSwimSprintStart(boolean original) {
        LocalPlayer self = (LocalPlayer) (Object) this;
        return original && !figura$sprintBlocked() && !((self.isUnderWater() || self.isSwimming()) && figura$swimBlocked());
    }

    @ModifyReturnValue(method = "shouldStopSwimSprinting", at = @At("RETURN"))
    private boolean figura$stopSwimSprint(boolean original) {
        return original || figura$swimBlocked() || figura$sprintBlocked();
    }

    @ModifyReturnValue(method = "shouldStopRunSprinting", at = @At("RETURN"))
    private boolean figura$stopUnderwaterSprint(boolean original) {
        return original || figura$sprintBlocked() || (((LocalPlayer) (Object) this).isUnderWater() && figura$swimBlocked());
    }
}
