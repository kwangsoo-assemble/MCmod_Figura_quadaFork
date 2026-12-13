package org.figuramc.figura.mixin.input;

import net.minecraft.client.resources.language.ClientLanguage;
import org.figuramc.figura.lua.api.keybind.VanillaMirrors;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 아바타 키의 바닐라 이름(figura.<해시>.<해시>)을 Lua 이름으로 — 바닐라 화면 · Key Filter 화면 · 정렬이 모두 번역으로 이름을 읽는다(0.1.6.31)
@Mixin(ClientLanguage.class)
public class ClientLanguageMixin {
    @Inject(method = "getOrDefault", at = @At("HEAD"), cancellable = true)
    private void figura$avatarKeyName(String key, String defaultValue, CallbackInfoReturnable<String> cir) {
        if (key != null && key.startsWith(VanillaMirrors.NAME_PREFIX)) {
            String name = VanillaMirrors.displayName(key);
            if (name != null)
                cir.setReturnValue(name);
        }
    }
}
