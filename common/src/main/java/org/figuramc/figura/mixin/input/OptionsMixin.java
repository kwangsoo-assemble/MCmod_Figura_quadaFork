package org.figuramc.figura.mixin.input;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import org.figuramc.figura.lua.api.keybind.VanillaMirrors;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Arrays;

// 아바타 키는 options.txt 에 쓰지도 읽지도 않는다 — 키 값 · 저장은 Figura 쪽 하나(0.1.6.31 · 하네스 M92)
// processOptions 는 저장 · 불러오기가 같이 쓰는 함수라 한 곳만 막으면 둘 다 빠진다(다른 모드가 부르는 options.save() 도)
@Mixin(Options.class)
public class OptionsMixin {
    @Redirect(
            method = "processOptions",
            at = @At(value = "FIELD", target = "Lnet/minecraft/client/Options;keyMappings:[Lnet/minecraft/client/KeyMapping;")
    )
    private KeyMapping[] figura$skipMirrors(Options options) {
        KeyMapping[] all = options.keyMappings;
        for (KeyMapping key : all) {
            if (VanillaMirrors.isMirror(key))
                return Arrays.stream(all).filter(k -> !VanillaMirrors.isMirror(k)).toArray(KeyMapping[]::new);
        }
        return all;
    }
}
