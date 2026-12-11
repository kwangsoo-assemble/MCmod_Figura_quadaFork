package org.figuramc.figura.mixin.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import org.figuramc.figura.gui.FiguraHudLayers;
import org.figuramc.figura.model.HudLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * HUD 부모 파츠 층 CHAT_FOCUSED — 채팅 창이 열리면 바닐라는 HUD 채팅을 건너뛰고
 * `ChatScreen.extractRenderState` 안에서 포커스된 채팅을 모은다(입력칸 배경 → 채팅 글 → 입력칸 · 명령 제안) — 26.4
 * 채팅 글 직후에 넣어 «채팅 글 위 · 입력칸 · 명령 제안 · 툴팁 밑» 이 된다
 */
@Mixin(ChatScreen.class)
public class ChatScreenHudLevelMixin {

    @Inject(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/ChatComponent;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/gui/Font;ILnet/minecraft/client/gui/components/ChatComponent$DisplayMode;Z)V", shift = At.Shift.AFTER))
    private void figura$afterFocusedChat(GuiGraphicsExtractor g, CallbackInfo ci) { FiguraHudLayers.upTo(g, HudLevel.CHAT_FOCUSED); }
}
