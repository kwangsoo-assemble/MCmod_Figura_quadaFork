package org.figuramc.figura.mixin.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.LivingEntity;
import org.figuramc.figura.avatar.AvatarManager;
import org.figuramc.figura.config.Configs;
import org.figuramc.figura.model.rendering.EntityRenderMode;
import org.figuramc.figura.utils.ui.UIHelper;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 26.4 — 인벤토리 엔티티 그리기가 EntityPortraitWidget.extractEntityInInventoryFollowsMouse(…, Entity) 로 옮겼다(크기 float · 마우스는 그래픽이 든다)
@Mixin(value = net.minecraft.client.gui.screens.social.EntityPortraitWidget.class, priority = 999)
public class InventoryScreenMixin {

    @Inject(method = "extractEntityInInventoryFollowsMouse(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIIIFFLnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private static void renderEntityInInventoryFollowsMouse(GuiGraphicsExtractor graphics, int x, int y, int i, int j, float size, float yOffset, net.minecraft.world.entity.Entity target, CallbackInfo ci) {
        if (!Configs.FIGURA_INVENTORY.value || AvatarManager.panic || !(target instanceof LivingEntity entity))
            return;
        float mouseX = graphics.mouseX();
        float mouseY = graphics.mouseY();
        float g = (float)(x + i) / 2.0F;
        float h = (float)(y + j) / 2.0F;
        float pitch = g - mouseX;
        float yaw = h - mouseY;
        Vector3f modelOffset = new Vector3f(0.0F, (entity.getBbHeight() / 2.0F + yOffset), 0);

        if (Configs.INVENTORY_SCISSOR.value) {
            graphics.enableScissor(x, y, i, j);
        }
        UIHelper.drawEntity(g, h, size, (float) Math.atan(yaw / 40f) * 20f, (float) -Math.atan(pitch / 40f) * 20f, entity, graphics, modelOffset, EntityRenderMode.MINECRAFT_GUI, x, y, i, j);
        if (Configs.INVENTORY_SCISSOR.value) {
            graphics.disableScissor();
        }
        ci.cancel();
    }
}
