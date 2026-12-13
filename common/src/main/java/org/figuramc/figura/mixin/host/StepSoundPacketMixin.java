package org.figuramc.figura.mixin.host;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import org.figuramc.figura.avatar.AvatarManager;
import org.figuramc.figura.utils.HostBody;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Set;
import java.util.UUID;

// ★ host:setWaterEffects · host:setStepSounds (0.1.6.32 · 하네스 M91 S3) — 남의 몸 소리는 서버가 위치 소리로 보낸다.
//   출처가 PLAYERS 이고 이름이 걸음 · 착지 · 헤엄(또는 물 튐)이며, 그 자리 가까이에 표에 든 플레이어가 있으면 버린다.
//   소리 패킷에는 누가 냈는지가 없어 자리로 가린다 — 가로 1.5칸 · 착지는 내 클라에서 아직 공중일 수 있어 위로 32칸까지.
@Mixin(ClientPacketListener.class)
public abstract class StepSoundPacketMixin {

    @Inject(method = "handleSoundEvent", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V", shift = At.Shift.AFTER), cancellable = true)
    private void figura$filterBodySound(ClientboundSoundPacket packet, CallbackInfo ci) {
        if ((HostBody.NO_STEP_SOUNDS.isEmpty() && HostBody.NO_WATER_EFFECTS.isEmpty()) || AvatarManager.panic)
            return;
        if (packet.getSource() != SoundSource.PLAYERS)
            return;
        Set<UUID> set = figura$setFor(packet.getSound().value().location().getPath());
        if (set == null || set.isEmpty())
            return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null)
            return;
        for (Player player : minecraft.level.players()) {
            if (!set.contains(player.getUUID()))
                continue;
            double dx = player.getX() - packet.getX();
            double dz = player.getZ() - packet.getZ();
            double dy = player.getY() - packet.getY();
            if (dx * dx + dz * dz <= 2.25 && dy >= -1.5 && dy <= 32) {
                ci.cancel();
                return;
            }
        }
    }

    // 엔티티에 묶인 소리 패킷 — 낸 엔티티가 실려 오니 자리 대신 그 엔티티로 가린다
    @Inject(method = "handleSoundEntityEvent", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/protocol/PacketUtils;ensureRunningOnSameThread(Lnet/minecraft/network/protocol/Packet;Lnet/minecraft/network/PacketListener;Lnet/minecraft/network/PacketProcessor;)V", shift = At.Shift.AFTER), cancellable = true)
    private void figura$filterBodyEntitySound(ClientboundSoundEntityPacket packet, CallbackInfo ci) {
        if ((HostBody.NO_STEP_SOUNDS.isEmpty() && HostBody.NO_WATER_EFFECTS.isEmpty()) || AvatarManager.panic)
            return;
        if (packet.getSource() != SoundSource.PLAYERS)
            return;
        Set<UUID> set = figura$setFor(packet.getSound().value().location().getPath());
        if (set == null || set.isEmpty())
            return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null)
            return;
        Entity entity = minecraft.level.getEntity(packet.getId());
        if (entity != null && set.contains(entity.getUUID()))
            ci.cancel();
    }

    private static Set<UUID> figura$setFor(String path) {
        if (path.endsWith(".step") || path.endsWith(".fall") || path.equals("block.amethyst_block.chime") || path.equals("entity.player.swim"))
            return HostBody.NO_STEP_SOUNDS;
        if (path.startsWith("entity.player.splash"))
            return HostBody.NO_WATER_EFFECTS;
        return null;
    }
}
