package org.figuramc.figura.mixin.host;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Abilities;
import org.figuramc.figura.lua.api.HostAPI;
import org.figuramc.figura.utils.HostBody;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

// ★ 날기 허용 · 수영 막기 (0.1.6.27 · SillyPlugin LocalPlayerMixin · 26.4 javap 로 자리 확인 — aiStep 의 Abilities.mayfly 읽기 하나)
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

    // ★ host:setSwimAllowed(false) — 바닐라 수영 판정은 «달리기 + 물속» 이고 서버도 같은 판정을 돌린다.
    //   클라 자세만 막으면 남 화면 · 리플레이에는 수영으로 보인다 → 물속 달리기 자체를 막아 서버에 달리기를 안 보낸다.
    @Unique
    private boolean figura$swimBlocked() {
        HostAPI host = HostBody.host();
        return host != null && !host.swimAllowed;
    }

    @ModifyReturnValue(method = "canStartSprinting", at = @At("RETURN"))
    private boolean figura$blockSwimSprintStart(boolean original) {
        LocalPlayer self = (LocalPlayer) (Object) this;
        return original && !((self.isUnderWater() || self.isSwimming()) && figura$swimBlocked());
    }

    @ModifyReturnValue(method = "shouldStopSwimSprinting", at = @At("RETURN"))
    private boolean figura$stopSwimSprint(boolean original) {
        return original || figura$swimBlocked();
    }

    @ModifyReturnValue(method = "shouldStopRunSprinting", at = @At("RETURN"))
    private boolean figura$stopUnderwaterSprint(boolean original) {
        return original || (((LocalPlayer) (Object) this).isUnderWater() && figura$swimBlocked());
    }
}
