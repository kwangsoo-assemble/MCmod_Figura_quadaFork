package org.figuramc.figura.mixin.gui;

import net.minecraft.client.gui.components.debug.DebugScreenEntryList;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.client.gui.components.debug.DebugScreenEntry;
import net.minecraft.resources.ResourceKey;
import org.figuramc.figura.gui.widgets.DebugEntryFigura;
import org.figuramc.figura.FiguraMod;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

@Mixin(DebugScreenEntryList.class)
public class DebugScreenEntryListMixin {
    @Final
    @Shadow
    private Map<ResourceKey<DebugScreenEntry>, DebugScreenEntryStatus> allStatuses;  // 26.4 — 키가 ResourceKey

    @Unique
    private void setFullDebugStatuses() {
        this.allStatuses.put(DebugEntryFigura.KEY, DebugScreenEntryStatus.IN_OVERLAY);
    }

    @Inject(method = "rebuildCurrentList", at = @At("HEAD"))
    private void injectSodiumSettings(CallbackInfo ci) {
        if (!this.allStatuses.containsKey(DebugEntryFigura.KEY)) {
            this.allStatuses.put(DebugEntryFigura.KEY, DebugScreenEntryStatus.IN_OVERLAY);
        }
    }
}
