package org.figuramc.figura.mixin.gui;

import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.core.Registry;
import net.minecraft.core.WritableRegistry;
import org.figuramc.figura.gui.widgets.DebugEntryFigura;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 26.4 — F3 항목이 레지스트리가 됐다(26.3 은 정적 register 함수). 바닐라 항목을 넣는 bootstrap 끝에서 같이 넣는다 — 레지스트리가 얼기 전이다
@Mixin(DebugScreenEntries.class)
public class DebugScreenEntriesMixin {
    @Inject(method = "bootstrap", at = @At("TAIL"))
    private static void figura$registerDebugEntry(WritableRegistry<DebugScreenEntry> registry, CallbackInfo ci) {
        Registry.register(registry, DebugEntryFigura.KEY, new DebugEntryFigura());
    }
}
