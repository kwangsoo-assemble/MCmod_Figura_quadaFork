package org.figuramc.figura.mixin.host;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.Block;
import org.figuramc.figura.lua.api.HostAPI;
import org.figuramc.figura.utils.HostBody;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// ★ host:setFriction(숫자) — 블록 미끄럼 값을 덮는다 (0.1.6.27 · SillyPlugin BlockMixin)
//   클라 스레드에서만 — 통합 서버(싱글) 스레드의 물리는 바닐라 그대로(SillyPlugin 은 서버 스레드도 덮었다)
@Mixin(Block.class)
public abstract class HostBodyBlockMixin {

    @Inject(method = "getFriction", at = @At("HEAD"), cancellable = true)
    private void figura$hostBlockFriction(CallbackInfoReturnable<Float> cir) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.player == null || !minecraft.isSameThread())
            return;
        HostAPI host = HostBody.host();
        if (host != null && host.frictionValue != null)
            cir.setReturnValue(host.frictionValue);
    }
}
