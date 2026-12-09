package org.figuramc.figura.serverdata;

import org.figuramc.figura.serverdata.ServerDataModel.Change;
import org.figuramc.figura.serverdata.ServerDataModel.Drained;
import org.figuramc.figura.serverdata.ServerDataModel.Entry;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * 아바타 사본 하나에 상태 변화를 나누는 규칙 — **순수**(Minecraft · 아바타를 모른다 · 하네스 `verify_core_serverdata.py` ⑤ 가 잰다).
 * <p>
 * 그 클라에서 주인 엔티티가 내려가 있는 동안(추적 밖 · 먼 텔레포트 직후)에는 `STATE_CHANGED` 를 돌리지 않는다 — 처리기가 옛 자리의 엔티티로 연출을 낸다.
 * 그렇다고 버리면 그 사본은 영영 옛 값이다(엔티티가 돌아와도 `ENTITY_INIT` 은 다시 안 돈다 · 서버는 «지워진» 이름을 다시 안 보낸다).
 * 그래서 이름마다 **처음 건드리기 전 값**만 쥐고 있다가, 엔티티가 돌아오면 «쥔 값 ↔ 지금 값» 이 다를 때만 한 번 낸다.
 * <ul>
 *   <li>그만 볼 때 DROP(자기 값 전부 지움) → 다시 볼 때 FULL 은 «값 → 없음 → 값» 이라 저절로 상쇄된다(안 본 사이 지워진 이름만 남는다).</li>
 *   <li>자기 값이 건드려진 이름은 돌아온 뒤 {@link #OWN_GRACE_TICKS} 틱을 더 기다린다 — 서버의 FULL 이 엔티티보다 한 틱 늦게 닿으면
 *       «없음» 이 먼저 나가 깜빡인다. 전역 값만 바뀐 이름은 돌아온 틱에 바로 낸다.</li>
 *   <li>쥐고 있는 이름에 새 변화가 오면 그것도 쥔다(순서가 뒤집히지 않게) · 쥔 것이 없는 이름은 예전처럼 바로 낸다.</li>
 * </ul>
 */
public final class HeldChanges {
    /** 돌아온 뒤 자기 값이 건드려진 이름을 더 쥐는 틱 수 */
    public static final int OWN_GRACE_TICKS = 3;

    /** 받는 쪽 — {@code subject == null} 이면 전역에서 온 값(대상 칸 nil) */
    public interface Sink {
        void state(String name, Entry now, Entry before, UUID subject);
    }

    /** {@code subject == null} = 이 아바타 자신(자기 값 · 전역을 한 이름으로 묶는다) · 아니면 watch 한 남 */
    private record Key(UUID subject, String name) {}

    private static final class Held {
        final Entry before;
        boolean own;

        Held(Entry before) {
            this.before = before;
        }
    }

    private final LinkedHashMap<Key, Held> held = new LinkedHashMap<>();
    private int presentTicks;

    public boolean isEmpty() {
        return held.isEmpty();
    }

    /**
     * 이번 틱에 꺼낸 변화를 이 아바타에 나눈다.
     *
     * @param h       이 아바타가 쥐고 있는 것(없으면 null)
     * @param present 주인 엔티티가 지금 이 클라에 있나
     * @return 쥐고 있는 것(비었으면 null) — 부른 쪽이 아바타 옆에 둔다
     */
    public static HeldChanges route(HeldChanges h, ServerDataModel model, Drained d, UUID owner, Predicate<UUID> watching, boolean present, Sink sink) {
        for (Change c : d.own()) {
            boolean self = c.subject().equals(owner);
            if (!self && !watching.test(c.subject())) continue;
            Key k = new Key(self ? null : c.subject(), c.name());
            if (!present || (h != null && h.held.containsKey(k))) {
                if (h == null) h = new HeldChanges();
                h.hold(k, c.before(), true);
            } else {
                sink.state(c.name(), c.now(), c.before(), c.subject());
            }
        }
        for (Change c : d.global()) {
            if (model.hasOwn(owner, c.name()) || ServerDataModel.touchedOwn(d, owner, c.name())) continue;
            Key k = new Key(null, c.name());
            if (!present || (h != null && h.held.containsKey(k))) {
                if (h == null) h = new HeldChanges();
                h.hold(k, c.before(), false);
            } else {
                sink.state(c.name(), c.now(), c.before(), null);
            }
        }
        if (h == null) return null;
        h.release(model, owner, watching, present, sink);
        return h.held.isEmpty() ? null : h;
    }

    private void hold(Key k, Entry before, boolean own) {
        Held x = held.get(k);
        if (x == null) held.put(k, x = new Held(before));
        x.own |= own;
    }

    private void release(ServerDataModel model, UUID owner, Predicate<UUID> watching, boolean present, Sink sink) {
        if (!present) {
            presentTicks = 0;
            return;
        }
        presentTicks++;
        for (Iterator<Map.Entry<Key, Held>> it = held.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Key, Held> e = it.next();
            Held x = e.getValue();
            if (x.own && presentTicks <= OWN_GRACE_TICKS) continue;
            it.remove();
            UUID subject = e.getKey().subject();
            String name = e.getKey().name();
            if (subject != null && !watching.test(subject)) continue;
            Entry now = model.effective(subject == null ? owner : subject, name);
            if (Entry.same(x.before, now)) continue;
            UUID to = subject != null ? subject : (x.own || model.hasOwn(owner, name)) ? owner : null;
            sink.state(name, now, x.before, to);
        }
    }
}
