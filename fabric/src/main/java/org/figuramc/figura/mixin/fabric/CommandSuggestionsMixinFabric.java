package org.figuramc.figura.mixin.fabric;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.minecraft.client.gui.components.CommandSuggestions;
import org.figuramc.figura.config.Configs;
import org.figuramc.figura.ducks.SuggestionsListAccessor;
import org.figuramc.figura.font.Emojis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.CompletableFuture;

@Mixin(CommandSuggestions.class)
public abstract class CommandSuggestionsMixinFabric {

    @Shadow private CommandSuggestions.SuggestionsList suggestions;

    @Shadow public abstract void showSuggestions(boolean narrateFirstSuggestion);

    @Unique private boolean emojiSuggestions;

    // 26.4 — 채팅(명령 아님) 제안은 SuggestionContext.suggest(값들, 빌더) 로 만든다 · 지역 변수 꼴이 바뀌어 호출을 감싼다
    //   마지막 낱말 = 빌더의 남은 글(26.3 의 string2.substring(j) 와 같다) · 바닐라 목록은 건드리지 않고 사본에 더한다
    @WrapOperation(method = "updateCommandInfo", at = @At(value = "INVOKE", target = "Lnet/minecraft/commands/suggestions/SuggestionContext;suggest(Ljava/lang/Iterable;Lcom/mojang/brigadier/suggestion/SuggestionsBuilder;)Ljava/util/concurrent/CompletableFuture;"))
    private CompletableFuture<Suggestions> addFiguraSuggestions(Iterable<String> values, SuggestionsBuilder builder, Operation<CompletableFuture<Suggestions>> original) {
        emojiSuggestions = false;
        if (Configs.EMOJIS.value != 0) {
            Collection<String> emojis = Emojis.getMatchingEmojis(builder.getRemaining());
            emojiSuggestions = !emojis.isEmpty();
            if (emojiSuggestions) {
                List<String> all = new ArrayList<>();
                values.forEach(all::add);
                all.addAll(emojis);
                values = all;
            }
        }
        return original.call(values, builder);
    }

    @Inject(method = "updateCommandInfo", at = @At(value = "INVOKE_ASSIGN", target = "Lnet/minecraft/commands/suggestions/SuggestionContext;suggest(Ljava/lang/Iterable;Lcom/mojang/brigadier/suggestion/SuggestionsBuilder;)Ljava/util/concurrent/CompletableFuture;", shift = At.Shift.AFTER))
    private void afterSuggesting(CallbackInfo ci) {
        if (emojiSuggestions && Configs.EMOJIS.value >= 2)
            this.showSuggestions(false);
    }

    @Inject(method = "showSuggestions", at = @At("RETURN"))
    private void showSuggestions(CallbackInfo ci) {
        if (emojiSuggestions && this.suggestions != null) {
            ((SuggestionsListAccessor) this.suggestions).figura$setFiguraList(true);
            emojiSuggestions = false;
        }
    }
}
