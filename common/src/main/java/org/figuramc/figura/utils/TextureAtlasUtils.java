package org.figuramc.figura.utils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

// 26.4 — 아틀라스는 텍스처 관리자에서 TextureAtlas 로 나오지 않는다(관리자는 핸들만 든다).
// Lua 가 주는 것은 그림 자리(textures/atlas/blocks.png 꼴)라 아틀라스 관리자를 돌며 같은 자리를 찾는다
public final class TextureAtlasUtils {

    private TextureAtlasUtils() {
    }

    public static @Nullable TextureAtlas byTextureLocation(Identifier location) {
        TextureAtlas[] found = new TextureAtlas[1];
        Minecraft.getInstance().getAtlasManager().forEach((id, atlas) -> {
            if (found[0] == null && (atlas.location().equals(location) || id.equals(location)))
                found[0] = atlas;
        });
        return found[0];
    }
}
