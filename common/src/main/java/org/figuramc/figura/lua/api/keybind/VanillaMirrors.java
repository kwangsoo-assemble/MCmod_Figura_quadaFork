package org.figuramc.figura.lua.api.keybind;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.figuramc.figura.FiguraMod;
import org.figuramc.figura.avatar.Avatar;
import org.figuramc.figura.mixin.input.KeyMappingAccessor;
import org.figuramc.figura.mixin.input.OptionsAccessor;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * 아바타 키바인드를 바닐라 키 목록(Options.keyMappings)에 넣고 뺀다 (26.4 · 0.1.6.31 · 하네스 M92).
 * 모두 렌더 스레드에서 — 아바타 스크립트는 다른 스레드에서 돌 수 있어 Minecraft.execute 로 넘긴다.
 */
public final class VanillaMirrors {

    public static final String NAME_PREFIX = "figura.";
    private static final String CATEGORY_PREFIX = "cat_";

    // 카테고리는 바닐라에서 지울 수 없다 — 이름마다 한 번만 등록하고 다시 쓴다(같은 id 를 두 번 등록하면 예외)
    private static final Map<String, KeyMapping.Category> CATEGORIES = new HashMap<>();
    private static final Map<Identifier, String> CATEGORY_LABELS = new HashMap<>();
    // 바닐라 키 이름 → 화면에 보일 Lua 이름(ClientLanguageMixin 이 읽는다)
    private static final Map<String, String> DISPLAY_NAMES = new HashMap<>();
    private static final Map<Avatar, List<VanillaMirrorKeyMapping>> BY_AVATAR = new WeakHashMap<>();
    private static final Set<Avatar> CLEANED = Collections.newSetFromMap(new WeakHashMap<>());

    private VanillaMirrors() {
    }

    public static String categoryLabel(Identifier id) {
        return CATEGORY_LABELS.get(id);
    }

    public static String displayName(String keyName) {
        return DISPLAY_NAMES.get(keyName);
    }

    public static boolean isMirror(KeyMapping mapping) {
        return mapping instanceof VanillaMirrorKeyMapping;
    }

    /** Lua newKeybind 의 넷째 인자 — 문자열(빈 것 제외)이고 내 아바타일 때만 붙인다 */
    public static void attach(Avatar owner, FiguraKeybind keybind, String category) {
        if (owner == null || !owner.isHost || category == null || category.isEmpty())
            return;
        Minecraft.getInstance().execute(() -> attachNow(owner, keybind, category));
    }

    public static void detachAll(Avatar owner) {
        if (owner == null || !owner.isHost)
            return;
        Minecraft.getInstance().execute(() -> detachNow(owner));
    }

    private static void attachNow(Avatar owner, FiguraKeybind keybind, String category) {
        if (CLEANED.contains(owner) || keybind.getMirror() != null)
            return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options == null)
            return;

        String categoryHash = hash(category);
        KeyMapping.Category cat = CATEGORIES.computeIfAbsent(categoryHash, h -> {
            Identifier id = Identifier.fromNamespaceAndPath(FiguraMod.MOD_ID, CATEGORY_PREFIX + h);
            CATEGORY_LABELS.put(id, category);
            return KeyMapping.Category.register(id);
        });

        // 같은 카테고리 · 같은 이름이면 다른 아바타여도 같은 바닐라 이름 — Key Filter 숨김 · KeyBindProfiles 프로필이 이어진다
        String base = NAME_PREFIX + categoryHash + "." + hash(keybind.getName());
        String name = base;
        Map<String, KeyMapping> all = KeyMappingAccessor.getAll();
        for (int n = 2; all.get(name) instanceof VanillaMirrorKeyMapping other; n++) {
            if (BY_AVATAR.getOrDefault(owner, List.of()).contains(other)) {
                name = base + "#" + n; // 한 아바타 안의 겹치는 이름
            } else {
                remove(other); // 아직 안 내려간 옛 아바타의 것
                break;
            }
        }

        VanillaMirrorKeyMapping mirror = new VanillaMirrorKeyMapping(name, keybind.getName(), keybind, keybind.getDefaultKeyValue(), cat);
        mirror.follow(keybind.getKeyValue());
        keybind.setMirror(mirror, category);
        DISPLAY_NAMES.put(name, keybind.getName());
        BY_AVATAR.computeIfAbsent(owner, a -> new ArrayList<>()).add(mirror);

        KeyMapping[] old = minecraft.options.keyMappings;
        KeyMapping[] next = Arrays.copyOf(old, old.length + 1);
        next[old.length] = mirror;
        ((OptionsAccessor) minecraft.options).figura$setKeyMappings(next);
        KeyMapping.resetMapping();
    }

    private static void detachNow(Avatar owner) {
        CLEANED.add(owner);
        List<VanillaMirrorKeyMapping> list = BY_AVATAR.remove(owner);
        if (list == null || list.isEmpty())
            return;
        for (VanillaMirrorKeyMapping mirror : list)
            remove(mirror);
    }

    private static void remove(VanillaMirrorKeyMapping mirror) {
        mirror.detach();
        mirror.getKeybind().setMirror(null, null);
        Map<String, KeyMapping> all = KeyMappingAccessor.getAll();
        if (all.get(mirror.getName()) == mirror) {
            all.remove(mirror.getName());
            DISPLAY_NAMES.remove(mirror.getName());
        }
        for (List<VanillaMirrorKeyMapping> list : BY_AVATAR.values())
            list.remove(mirror);

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.options != null) {
            KeyMapping[] next = Arrays.stream(minecraft.options.keyMappings).filter(k -> k != mirror).toArray(KeyMapping[]::new);
            ((OptionsAccessor) minecraft.options).figura$setKeyMappings(next);
        }
        KeyMapping.resetMapping();
    }

    private static String hash(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-1").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest).substring(0, 12);
        } catch (Exception e) {
            return Integer.toHexString(text.hashCode());
        }
    }
}
