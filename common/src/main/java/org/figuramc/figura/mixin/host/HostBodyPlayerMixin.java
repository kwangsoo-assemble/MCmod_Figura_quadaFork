package org.figuramc.figura.mixin.host;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.player.Player;
import org.figuramc.figura.utils.HostBody;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// ★ 노클립 (0.1.6.27 · SillyPlugin PlayerMixin) — Player.tick 머리의 «noPhysics = isSpectator()» 와 «관전이면 땅에서 뗌» 둘 다
@Mixin(Player.class)
public abstract class HostBodyPlayerMixin {

    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;isSpectator()Z"))
    private boolean figura$noclipTick(Player instance, Operation<Boolean> original) {
        return original.call(instance) || HostBody.shouldNoclip(instance);
    }
}
