package org.figuramc.figura.utils;

import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.figuramc.figura.FiguraMod;
import org.figuramc.figura.avatar.Avatar;
import org.figuramc.figura.avatar.AvatarManager;
import org.figuramc.figura.lua.api.HostAPI;
import org.figuramc.figura.math.vector.FiguraVec2;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 몸 조종 · 몸 상태 API(0.1.6.27 · 하네스 M90 S2 — SillyPlugin 쓰임 기능을 코어로) 의 공용 자리.
 *
 * <p>두 갈래다.
 * <ul>
 *   <li><b>호스트 몸</b>(중력 · 마찰 · 날기 · 노클립 · 밀림 · 수영 · 손 흔들림) — 값은 호스트 아바타의 {@link HostAPI} 에 있고,
 *       믹스인은 {@link #host()} 로 «지금 살아 있는 호스트 아바타» 의 것만 읽는다. 아바타가 내려가거나 스크립트 오류 · 패닉이면
 *       {@code null} 이라 저절로 바닐라로 돌아온다(엔티티 값을 직접 바꾸지 않는다 — 되돌릴 일이 없게).</li>
 *   <li><b>자기 몸 표시</b>(충돌 상자 크기 · 달리기 먼지) — 아바타가 «자기가 입힌 엔티티» 에만 건다. 보는 모든 클라에서 먹는다
 *       (SillyPlugin 그대로 — 남이 보는 화면에서 꺼져야 하는 기능이다). 아바타가 지워지면 {@link #release(Avatar)}.</li>
 * </ul>
 * 치트 게이트(설정 · MOTD 옵트아웃)는 옮기지 않았다(🙋 결정) — 남의 아바타가 내 몸을 움직이지 못하는 것은 호스트 규칙이 막는다.
 */
public final class HostBody {

    private HostBody() {}

    /** 엔티티 UUID → 충돌 상자 배율(x 너비 · y 높이) · 0.05 ~ 16 · 플레이어 · 몹(CEM) 같은 표 */
    public static final Map<UUID, FiguraVec2> BOX_SCALES = new ConcurrentHashMap<>();
    /** 달리기 먼지를 끈 엔티티 UUID */
    public static final Set<UUID> NO_SPRINT_PARTICLES = ConcurrentHashMap.newKeySet();

    /** GameRenderer.renderLevel 이 카메라(월드 투영)용으로 bobView 를 부르는 동안 true — 그 호출에는 손 흔들림 배율을 안 건다 */
    public static boolean cameraPass = false;
    /** 지난 틱에 날기 허용을 true 로 덮었나 — 덮개가 사라진 틱에 «허용 없이 나는 중» 을 내린다 */
    public static boolean mayFlyWasForced = false;

    /** 지금 살아 있는 호스트 아바타의 HostAPI · 없으면(아바타 없음 · 오류 · 패닉 · 월드 밖) null */
    public static HostAPI host() {
        if (AvatarManager.panic)
            return null;
        Avatar avatar = AvatarManager.getLoadedAvatar(FiguraMod.getLocalPlayerUUID());
        if (avatar == null || !avatar.isHost || avatar.scriptError || avatar.luaRuntime == null)
            return null;
        return avatar.luaRuntime.host;
    }

    /** 이 엔티티가 내 클라의 내 몸(LocalPlayer)인가 */
    public static boolean isLocalPlayer(Entity entity) {
        return entity != null && entity == Minecraft.getInstance().player;
    }

    /**
     * 노클립 — 내 클라의 내 몸, 그리고 통합 서버(싱글 · LAN 주인)의 내 ServerPlayer 도(서버가 벽 속 위치를 되돌리지 않게 · SillyPlugin 그대로).
     */
    public static boolean shouldNoclip(Entity entity) {
        if (!(entity instanceof Player))
            return false;
        if (!isLocalPlayer(entity)) {
            MinecraftServer server = entity.level().getServer();
            if (server == null || server.isDedicatedServer() || !entity.getUUID().equals(FiguraMod.getLocalPlayerUUID()))
                return false;
        }
        HostAPI host = host();
        return host != null && host.noclip;
    }

    public static double clampBoxScale(double value) {
        if (Double.isNaN(value) || value < 0.05) return 0.05;
        return Math.min(value, 16.0);
    }

    /** 충돌 상자 배율을 건다 · null = 바닐라 */
    public static void setBoxScale(UUID owner, FiguraVec2 scale) {
        if (scale == null) BOX_SCALES.remove(owner);
        else BOX_SCALES.put(owner, FiguraVec2.of(clampBoxScale(scale.x), clampBoxScale(scale.y)));
        Entity entity = EntityUtils.getEntityByUUID(owner);
        if (entity != null) entity.refreshDimensions();
    }

    /** 아바타가 지워지거나 스크립트가 멈출 때 — 자기 몸 표시를 바닐라로 */
    public static void release(Avatar avatar) {
        if (avatar == null || avatar.owner == null)
            return;
        NO_SPRINT_PARTICLES.remove(avatar.owner);
        if (BOX_SCALES.remove(avatar.owner) != null) {
            Entity entity = EntityUtils.getEntityByUUID(avatar.owner);
            if (entity != null) entity.refreshDimensions();
        }
    }

    /** 1인칭 손 흔들림 배율 — 호스트 아바타의 값 · 없으면 1(바닐라) */
    public static float bobScale() {
        HostAPI host = host();
        return host == null ? 1f : host.handBob.get();
    }

    public static float swayScale() {
        HostAPI host = host();
        return host == null ? 1f : host.handSway.get();
    }

    /**
     * 배율 하나 — 지금 보이는 값에서 목표까지 실제 시간으로 smoothstep 전환(SillyPlugin {@code HandBob.Channel} 그대로).
     * 0 ~ 10 으로 자른다.
     */
    public static final class Channel {
        public static final float MIN = 0f;
        public static final float MAX = 10f;

        private float from = 1f;
        private float to = 1f;
        private long startNanos = 0L;
        private long durationNanos = 0L;

        /** 지금 보이는 값 — 프레임마다 부른다 */
        public float get() {
            if (durationNanos <= 0L) return to;
            long elapsed = System.nanoTime() - startNanos;
            if (elapsed >= durationNanos) return to;
            float t = Math.max(0f, (float) elapsed / (float) durationNanos);
            float s = t * t * (3f - 2f * t);
            return from + (to - from) * s;
        }

        /** ticks ≤ 0 이면 바로 · 전환 중에 다시 불러도 지금 보이는 값에서 이어 가므로 튀지 않는다 */
        public void set(float target, int ticks) {
            if (Float.isNaN(target)) target = 1f;
            target = Math.max(MIN, Math.min(MAX, target));
            float current = get();
            from = current;
            to = target;
            startNanos = System.nanoTime();
            durationNanos = Math.max(0, ticks) * 50_000_000L;
            if (durationNanos <= 0L) from = target;
        }
    }
}
