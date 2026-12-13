package org.figuramc.figura.lua.api.keybind;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;

/**
 * 아바타 키바인드를 바닐라 옵션 › 조작 › 키 설정에 비추는 키 (26.4 · 0.1.6.31 · 하네스 M92).
 * 키 값은 Figura 키 하나다 — 바닐라 화면 · 다른 모드가 setKey 를 부르면 Figura 키로 넘긴다.
 * 바닐라 눌림 지도(MAP)에는 들어가지 않는다(KeyMappingMixin) — 눌림은 Figura 가 따로 받는다.
 * options.txt 에도 안 남는다(OptionsMixin) · 아바타가 내려가면 VanillaMirrors 가 뗀다.
 */
public class VanillaMirrorKeyMapping extends KeyMapping {

    private final FiguraKeybind keybind;
    private final String displayName;
    private boolean detached;

    public VanillaMirrorKeyMapping(String name, String displayName, FiguraKeybind keybind, InputConstants.Key defaultKey, KeyMapping.Category category) {
        super(name, defaultKey.getType(), defaultKey.getValue(), category);
        this.keybind = keybind;
        this.displayName = displayName;
    }

    public FiguraKeybind getKeybind() {
        return keybind;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isDetached() {
        return detached;
    }

    void detach() {
        this.detached = true;
    }

    // 바닐라 화면 · KeyBindProfiles · 초기화 버튼 — Figura 키로 넘긴다(떼어진 뒤엔 바닐라 값만)
    @Override
    public void setKey(InputConstants.Key key) {
        super.setKey(key);
        if (!detached)
            keybind.setKeyFromMirror(key);
    }

    // Figura 쪽에서 바뀐 값을 따라간다 — 되돌아 부르지 않는다
    void follow(InputConstants.Key key) {
        super.setKey(key);
    }
}
