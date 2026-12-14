package org.figuramc.figura.utils;

import net.minecraft.network.chat.Component;
import org.figuramc.figura.FiguraMod;
import org.figuramc.figura.avatar.Avatar;
import org.figuramc.figura.avatar.AvatarManager;
import org.figuramc.figura.model.FiguraModelPart;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * 아바타별 시간 재기 — {@code /figura perf}. 바닐라 프로파일러(F3 + L)는 파츠마다 구간을 찍어 켜는 동안 몇 배 느려진다.
 * 여기는 아바타 · 패스 단위 몇 칸만 재므로 재는 값이 결과를 안 바꾼다. 꺼져 있으면 {@link #active} 검사 하나뿐이다.
 *
 * <p>칸: 틱 Lua · 월드 렌더 Lua · 렌더 Lua · 순회(파츠 Lua 포함 · 정점 쓰기 제외) · 정점 쓰기(대기열 람다 — 바닐라 prepare 단계에서 돈다)
 * · 애니(프레임마다 BB 애니 적용) · 대기열 이벤트(핑 등 — 틱 · 렌더 Lua 안에서 돌므로 그 칸과 겹친다)
 * · 할당(메인 스레드 바이트 — 틱 · 애니 · 아바타 렌더 둘레 · 정점 쓰기는 빠짐).
 */
public final class PerfProbe {

    public enum Slot { TICK, WORLD_RENDER_LUA, RENDER_LUA, TRAVERSE, VERTEX, ANIM, EVENTS }
    public enum Count { PARTS, FACES, CULLED_PARTS, CULLED_FRAMES, EVENTS, ALLOC_BYTES }

    /** 스레드 할당 바이트 — HotSpot 이 아니거나 꺼져 있으면 null(할당 칸이 비고 머리에 «alloc n/a») */
    private static final com.sun.management.ThreadMXBean ALLOC = allocBean();

    public static volatile boolean active;

    private static final Map<Avatar, Stat> STATS = new ConcurrentHashMap<>();
    private static long frames, ticks, startNanos, endNanos;
    private static Consumer<Component> reply;

    private static final class Stat {
        final String label;
        final long[] nanos = new long[Slot.values().length];
        final long[] counts = new long[Count.values().length];

        Stat(Avatar avatar) {
            String who = avatar.entityName == null || avatar.entityName.isBlank() ? avatar.owner.toString().substring(0, 8) : avatar.entityName;
            this.label = who + " [" + avatar.name + "]" + (avatar.isHost ? " *" : "");
        }
    }

    private PerfProbe() {}

    // -- 재는 자리 -- //

    /** 꺼져 있으면 0 — {@link #stop} 이 0 을 보고 아무것도 안 한다 */
    public static long start() {
        return active ? System.nanoTime() : 0L;
    }

    public static void stop(Avatar avatar, Slot slot, long t0) {
        if (t0 == 0L || avatar == null || !active)
            return;
        STATS.computeIfAbsent(avatar, Stat::new).nanos[slot.ordinal()] += System.nanoTime() - t0;
    }

    public static void count(Avatar avatar, Count what, long n) {
        if (!active || avatar == null)
            return;
        STATS.computeIfAbsent(avatar, Stat::new).counts[what.ordinal()] += n;
    }

    /** 꺼져 있거나 못 재면 -1 — {@link #allocStop} 이 -1 을 보고 아무것도 안 한다 */
    public static long allocStart() {
        return active && ALLOC != null ? ALLOC.getCurrentThreadAllocatedBytes() : -1L;
    }

    public static void allocStop(Avatar avatar, long a0) {
        if (a0 < 0L || !active || avatar == null)
            return;
        count(avatar, Count.ALLOC_BYTES, ALLOC.getCurrentThreadAllocatedBytes() - a0);
    }

    private static com.sun.management.ThreadMXBean allocBean() {
        try {
            if (java.lang.management.ManagementFactory.getThreadMXBean() instanceof com.sun.management.ThreadMXBean b && b.isThreadAllocatedMemorySupported()) {
                if (!b.isThreadAllocatedMemoryEnabled())
                    b.setThreadAllocatedMemoryEnabled(true);
                return b;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** 대기열 정점 쓰기를 감싼다 — 쓸 때(나중 단계) 그 아바타 칸에 더한다 */
    public static <T> Consumer<T> wrapVertex(Avatar avatar, Consumer<T> writer) {
        if (!active)
            return writer;
        return vc -> {
            long t0 = System.nanoTime();
            writer.accept(vc);
            stop(avatar, Slot.VERTEX, t0);
        };
    }

    public static void frame() {
        if (active) frames++;
    }

    // -- 명령 -- //

    public static boolean begin(int seconds, Consumer<Component> replyTo) {
        if (active)
            return false;
        STATS.clear();
        frames = ticks = 0;
        reply = replyTo;
        startNanos = System.nanoTime();
        endNanos = startNanos + seconds * 1_000_000_000L;
        active = true;
        return true;
    }

    /** 클라 틱마다 — 시간이 다 되면 표를 쓴다 */
    public static void tick() {
        if (!active)
            return;
        ticks++;
        if (System.nanoTime() < endNanos)
            return;
        active = false;
        finish();
    }

    private static void finish() {
        double secs = (System.nanoTime() - startNanos) / 1e9;
        long f = Math.max(frames, 1), t = Math.max(ticks, 1);
        List<Map.Entry<Avatar, Stat>> rows = new ArrayList<>(STATS.entrySet());
        rows.sort((a, b) -> Long.compare(renderNanos(b.getValue()), renderNanos(a.getValue())));

        StringBuilder sb = new StringBuilder();
        sb.append(String.format("figura perf: %.1f s, frames %d (%.1f fps), ticks %d%n", secs, frames, frames / secs, ticks));
        sb.append("ms/frame: wrLua = WORLD_RENDER Lua, rLua = RENDER Lua, trav = part traversal (part Lua incl.), vert = vertex writing, sum = wrLua+rLua+trav+vert\n");
        sb.append("ms/tick: tick = whole avatar tick. Per frame: parts, faces drawn, culledParts, culledFrames = frames skipped by avatar culling\n");
        sb.append("anim = BB animation apply ms/frame (not in sum). ev = queued events (pings etc.) ms/s and count/s, overlaps tick/rLua. allocKB = main-thread KB/frame around tick+anim+render (vertex writing excluded)" + (ALLOC == null ? " - alloc n/a" : "") + "\n");
        sb.append(String.format("%8s %8s %8s %8s %8s | %8s | %8s %9s %8s %8s | %7s %7s %6s %8s  %s%n",
                "sum", "wrLua", "rLua", "trav", "vert", "tick", "parts", "faces", "cParts", "cFrames", "anim", "ev", "ev/s", "allocKB", "avatar"));
        double total = 0;
        for (Map.Entry<Avatar, Stat> e : rows) {
            Stat s = e.getValue();
            double wr = ms(s.nanos[Slot.WORLD_RENDER_LUA.ordinal()], f), r = ms(s.nanos[Slot.RENDER_LUA.ordinal()], f);
            double tr = ms(s.nanos[Slot.TRAVERSE.ordinal()], f), v = ms(s.nanos[Slot.VERTEX.ordinal()], f);
            total += wr + r + tr + v;
            sb.append(String.format("%8.3f %8.3f %8.3f %8.3f %8.3f | %8.3f | %8.0f %9.0f %8.0f %8d | %7.3f %7.3f %6.1f %8.1f  %s%n",
                    wr + r + tr + v, wr, r, tr, v, ms(s.nanos[Slot.TICK.ordinal()], t),
                    s.counts[Count.PARTS.ordinal()] / (double) f, s.counts[Count.FACES.ordinal()] / (double) f,
                    s.counts[Count.CULLED_PARTS.ordinal()] / (double) f, s.counts[Count.CULLED_FRAMES.ordinal()],
                    ms(s.nanos[Slot.ANIM.ordinal()], f), s.nanos[Slot.EVENTS.ordinal()] / 1e6 / secs, s.counts[Count.EVENTS.ordinal()] / secs,
                    s.counts[Count.ALLOC_BYTES.ordinal()] / 1024.0 / f, s.label));
        }
        sb.append(String.format("total %.3f ms/frame over %d avatars%n", total, rows.size()));
        STATS.clear();

        String name = "perf_" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + ".txt";
        String where = write(name, sb.toString());
        FiguraMod.LOGGER.info("[figura perf]\n{}", sb);
        if (reply != null)
            reply.accept(Component.literal("figura perf -> " + where + String.format(", total %.2f ms/frame", total)));
        reply = null;
    }

    // -- 크기 -- //

    public static String sizeReport() {
        StringBuilder sb = new StringBuilder();
        sb.append(String.format("%8s %7s %5s %5s %6s %9s  %s%n", "faces", "parts", "tex", "ctex", "anims", "bytes", "avatar"));
        AvatarManager.executeAll("perfSize", avatar -> {
            if (avatar.renderer == null || avatar.renderer.root == null)
                return;
            long[] c = new long[2];
            countParts(avatar.renderer.root, c);
            String who = avatar.entityName == null || avatar.entityName.isBlank() ? avatar.owner.toString().substring(0, 8) : avatar.entityName;
            sb.append(String.format("%8d %7d %5d %5d %6d %9d  %s [%s]%n", c[0], c[1],
                    avatar.renderer.textureSetCount(), avatar.renderer.customTextures.size(),
                    avatar.animations.size(), avatar.fileSize, who, avatar.name));
        });
        return sb.toString();
    }

    private static void countParts(FiguraModelPart part, long[] c) {
        c[1]++;
        if (part.facesByTexture != null)
            for (int n : part.facesByTexture)
                c[0] += n;
        for (FiguraModelPart child : part.children)
            countParts(child, c);
    }

    public static String write(String name, String text) {
        try {
            Path dir = IOUtils.getOrCreateDir(FiguraMod.getFiguraDirectory(), "perf");
            Path file = dir.resolve(name);
            Files.writeString(file, text, StandardCharsets.UTF_8);
            return "figura/perf/" + name;
        } catch (IOException e) {
            FiguraMod.LOGGER.error("figura perf: could not write {}", name, e);
            return "(log only)";
        }
    }

    private static long renderNanos(Stat s) {
        return s.nanos[Slot.WORLD_RENDER_LUA.ordinal()] + s.nanos[Slot.RENDER_LUA.ordinal()] + s.nanos[Slot.TRAVERSE.ordinal()] + s.nanos[Slot.VERTEX.ordinal()];
    }

    private static double ms(long nanos, long per) {
        return nanos / 1e6 / per;
    }
}
