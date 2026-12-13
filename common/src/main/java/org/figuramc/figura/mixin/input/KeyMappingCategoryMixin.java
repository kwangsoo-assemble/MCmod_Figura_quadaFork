package org.figuramc.figura.mixin.input;

import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.figuramc.figura.lua.api.keybind.VanillaMirrors;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 아바타가 준 카테고리 이름을 머리글에 그대로 — 바닐라 머리글은 번역 키에서만 오고, 한글 · 띄어쓰기는 id 가 못 받는다(0.1.6.31)
@Mixin(KeyMapping.Category.class)
public class KeyMappingCategoryMixin {
    @Shadow @Final private Identifier id;

    @Inject(method = "label", at = @At("HEAD"), cancellable = true)
    private void figura$avatarLabel(CallbackInfoReturnable<Component> cir) {
        String label = VanillaMirrors.categoryLabel(this.id);
        if (label != null)
            cir.setReturnValue(Component.literal(label));
    }
}
