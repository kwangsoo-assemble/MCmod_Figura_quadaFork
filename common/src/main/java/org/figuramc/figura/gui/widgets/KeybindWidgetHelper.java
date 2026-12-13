package org.figuramc.figura.gui.widgets;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import org.figuramc.figura.FiguraMod;
import org.figuramc.figura.lua.api.keybind.FiguraKeybind;
import org.figuramc.figura.lua.api.keybind.VanillaMirrors;
import org.figuramc.figura.utils.FiguraText;
import org.figuramc.figura.utils.ui.UIHelper;

import java.util.List;

public class KeybindWidgetHelper {

    private Component tooltip;
    private boolean vanillaConflict, avatarConflict;

    public void renderConflictBars(GuiGraphicsExtractor gui, int x, int y, int width, int height) {
        // conflict bars
        if (vanillaConflict || avatarConflict) {
            if (avatarConflict) {
                gui.fill(x, y, x + width, y + height, TextColor.YELLOW.getValue() | 0xFF000000);
                x -= width + 4;
            }
            if (vanillaConflict) {
                gui.fill(x, y, x + width, y + height, TextColor.RED.getValue() | 0xFF000000);
            }
        }
    }

    public void renderTooltip() {
        if (tooltip != null)
            UIHelper.setTooltip(tooltip);
    }


    // -- texts -- // 



    // must be called before getText()
    public void setTooltip(FiguraKeybind keybind, List<FiguraKeybind> keyBindings) {
        MutableComponent text = Component.empty();

        // avatar conflicts
        Component avatar = checkForAvatarConflicts(keybind, keyBindings);
        boolean hasAvatarConflict = avatar != null && !avatar.getString().isBlank();
        if (hasAvatarConflict)
            text.append(avatar);

        // vanilla conflicts
        Component vanilla = checkForVanillaConflicts(keybind);
        if (vanilla != null && !vanilla.getString().isBlank()) {
            if (hasAvatarConflict)
                text.append("\n");
            text.append(vanilla);
        }

        // set tooltip
        setTooltipTail(text);
    }

    public void setTooltip(KeyMapping keybind) {
        MutableComponent text = Component.empty();

        // vanilla conflicts
        Component vanilla = checkForVanillaConflicts(keybind);
        if (vanilla != null && !vanilla.getString().isBlank())
            text.append(vanilla);

        // set tooltip
        setTooltipTail(text);
    }

    private void setTooltipTail(Component text) {
        if (vanillaConflict || avatarConflict) {
            this.tooltip = FiguraText.of("gui.duplicate_keybind", text);
        } else {
            this.tooltip = null;
        }
    }

    public Component getText(boolean isDefault, boolean isSelected, Component initialMessage) {
        // button message
        MutableComponent message = initialMessage.copy();
        if (isDefault || isSelected) message.withStyle(ChatFormatting.WHITE);
        else message.withStyle(FiguraMod.getAccentColor());

        if (isSelected) message.withStyle(ChatFormatting.UNDERLINE);

        if (this.avatarConflict || this.vanillaConflict) {
            MutableComponent left = Component.literal("[ ").withStyle(this.vanillaConflict ? ChatFormatting.RED : ChatFormatting.YELLOW);
            MutableComponent right = Component.literal(" ]").withStyle(this.avatarConflict ? ChatFormatting.YELLOW : ChatFormatting.RED);
            message = left.append(message).append(right);
        }

        // selected
        if (isSelected)
            message = Component.literal("> ").append(message).append(" <").withStyle(FiguraMod.getAccentColor());

        return message;
    }


    // -- avatar conflict -- // 


    public Component checkForAvatarConflicts(FiguraKeybind keybind, List<FiguraKeybind> keyBindings) {
        this.avatarConflict = false;

        // 26.4: «지정 안 됨» 은 SDL 0 이다(1.21.8 GLFW 는 -1) — 번호 대신 이름으로 가린다
        if (isUnbound(keybind))
            return null;
        int id = keybind.getID();

        MutableComponent message = Component.empty();
        for (FiguraKeybind keyBinding : keyBindings) {
            if (keyBinding != keybind && !isUnbound(keyBinding) && keyBinding.getID() == id) {
                this.avatarConflict = true;
                message.append(Component.literal("\n• ").withStyle(ChatFormatting.YELLOW).append(keyBinding.getName()));
            }
        }

        return message;
    }


    private static boolean isUnbound(FiguraKeybind keybind) {
        return InputConstants.UNKNOWN.getName().equals(keybind.getKey());
    }


    // -- vanilla conflict -- // 


    public Component checkForVanillaConflicts(FiguraKeybind keybind) {
        this.vanillaConflict = false;
        if (isUnbound(keybind))
            return null;

        String keyName = keybind.getKey();
        MutableComponent message = Component.empty();
        for (KeyMapping key : Minecraft.getInstance().options.keyMappings) {
            if (VanillaMirrors.isMirror(key))
                continue; // 아바타 키를 비추는 키 — 자기와 충돌로 치지 않는다
            if (key.saveString().equals(keyName)) {
                this.vanillaConflict = true;
                message.append(Component.literal("\n• ").withStyle(ChatFormatting.RED)
                        .append(key.getCategory().label())
                        .append(": ")
                        .append(Component.translatable(key.getName()))
                );
            }
        }

        return message;
    }

    public Component checkForVanillaConflicts(KeyMapping keybind) {
        this.vanillaConflict = false;
        if (keybind.isUnbound())
            return null;

        String keyName = keybind.saveString();
        MutableComponent message = Component.empty();
        for (KeyMapping key : Minecraft.getInstance().options.keyMappings) {
            if (VanillaMirrors.isMirror(key))
                continue; // 아바타 키를 비추는 키 — 자기와 충돌로 치지 않는다
            if (key != keybind && key.saveString().equals(keyName)) {
                this.vanillaConflict = true;
                message.append(Component.literal("\n• ").withStyle(ChatFormatting.RED)
                        .append(key.getCategory().label())
                        .append(": ")
                        .append(Component.translatable(key.getName()))
                );
            }
        }

        return message;
    }
}
