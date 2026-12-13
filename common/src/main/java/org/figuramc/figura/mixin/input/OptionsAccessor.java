package org.figuramc.figura.mixin.input;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

// 바닐라 키 목록에 아바타 키를 넣고 뺀다(VanillaMirrors · 0.1.6.31) — 바닐라는 켤 때 한 번 만드는 final 배열이다
@Mixin(Options.class)
public interface OptionsAccessor {
    @Mutable
    @Accessor("keyMappings")
    void figura$setKeyMappings(KeyMapping[] keyMappings);
}
