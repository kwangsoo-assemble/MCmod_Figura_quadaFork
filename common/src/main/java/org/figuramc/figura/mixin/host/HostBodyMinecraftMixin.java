package org.figuramc.figura.mixin.host;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.world.entity.player.Inventory;
import org.figuramc.figura.lua.api.HostAPI;
import org.figuramc.figura.utils.HostBody;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// ★ 시점 강제 · 핫바 · 손 바꾸기 막기 (0.1.6.30 · 하네스 M91 S1) — 키를 막지 않고 키가 부르는 동작만 건너뛴다
@Mixin(Minecraft.class)
public abstract class HostBodyMinecraftMixin {

    // 매 틱 키 처리 앞에서 시점 강제를 건다 · 강제가 사라진 틱에 이전 시점으로 되돌린다
    @Inject(method = "handleKeybinds", at = @At("HEAD"))
    private void figura$applyForcedCamera(CallbackInfo ci) {
        HostBody.tickForcedCamera((Minecraft) (Object) this);
    }

    // F5 — 강제 중이면 바꾸지 않는다(consumeClick 은 이미 먹어서 눌림이 쌓이지 않는다)
    @WrapOperation(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Options;setCameraType(Lnet/minecraft/client/CameraType;)V"))
    private void figura$blockPerspectiveKey(Options options, CameraType type, Operation<Void> original) {
        if (HostBody.forcedCamera() == null)
            original.call(options, type);
    }

    // 숫자 키 — 관전 메뉴 갈래 · 크리에이티브 핫바 저장 갈래는 이 호출이 아니라 그대로 돈다 · 서버 슬롯 지정도 다른 자리다
    @WrapOperation(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Inventory;setSelectedSlot(I)V"))
    private void figura$blockHotbarKey(Inventory inventory, int slot, Operation<Void> original) {
        HostAPI host = HostBody.controlHost(((Minecraft) (Object) this).player);
        if (host == null || host.hotbarAllowed)
            original.call(inventory, slot);
    }

    // F 손 바꾸기 — 같은 메서드에 send 가 여럿이라 패킷 종류로 가른다(ordinal 에 기대지 않는다)
    @WrapOperation(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;send(Lnet/minecraft/network/protocol/Packet;)V"))
    private void figura$blockOffhandSwap(ClientPacketListener connection, Packet<?> packet, Operation<Void> original) {
        if (packet instanceof ServerboundPlayerActionPacket action && action.getAction() == ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND) {
            HostAPI host = HostBody.controlHost(((Minecraft) (Object) this).player);
            if (host != null && !host.offhandSwapAllowed)
                return;
        }
        original.call(connection, packet);
    }
}
