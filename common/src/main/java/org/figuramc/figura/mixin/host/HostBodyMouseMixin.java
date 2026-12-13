package org.figuramc.figura.mixin.host;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.world.entity.player.Inventory;
import org.figuramc.figura.lua.api.HostAPI;
import org.figuramc.figura.utils.HostBody;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// ★ host:setHotbarAllowed(false) 의 휠 쪽 (0.1.6.30 · M91 S1) — 관전 갈래(메뉴 · 날기 속도)는 이 호출이 아니라 그대로 돈다
//   액션휠 · 팝업 메뉴의 휠(MouseHandlerMixin.onScroll HEAD)은 그보다 먼저 취소하므로 겹치지 않는다
@Mixin(MouseHandler.class)
public abstract class HostBodyMouseMixin {

    @WrapOperation(method = "onScroll", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;setSelectedSlot(I)V"))
    private void figura$blockHotbarScroll(Inventory inventory, int slot, Operation<Void> original) {
        HostAPI host = HostBody.controlHost(Minecraft.getInstance().player);
        if (host == null || host.hotbarAllowed)
            original.call(inventory, slot);
    }
}
