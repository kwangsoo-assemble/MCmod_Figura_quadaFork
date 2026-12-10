package org.figuramc.figura.mixin.render.renderers;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.figuramc.figura.FiguraMod;
import org.figuramc.figura.avatar.Avatar;
import org.figuramc.figura.avatar.AvatarManager;
import org.figuramc.figura.lua.api.vanilla_model.VanillaModelPart;
import org.figuramc.figura.math.matrix.FiguraMat4;
import org.figuramc.figura.model.ParentType;
import org.figuramc.figura.model.rendering.EntityRenderMode;
import org.figuramc.figura.utils.RenderUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FirstPersonHandsAndItemsRenderer.class)
public abstract class ItemInHandRendererMixin {

    @Shadow
    protected abstract void submitPlayerArm(PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int lightCoords, float inverseArmHeight, float attackValue, InteractionHand hand, HumanoidArm arm, PlayerRenderState playerState);  // 26.4 — renderPlayerArm 이 이름 · 손 인자를 바꿨다

    @Unique Avatar avatar;

    @Inject(method = "submitHandsWithItems", at = @At("HEAD"))
    private void onSubmitHandsWithItems(float partialTicks, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, CallbackInfo ci) {
        var player = Minecraft.getInstance().player;
        avatar = player == null ? null : AvatarManager.getAvatarForPlayer(player.getUUID());
        RenderUtils.firstPersonItemPass = avatar != null;
        if (avatar == null)
            return;

        FiguraMod.pushProfiler(FiguraMod.MOD_ID);
        FiguraMod.pushProfiler(avatar);
        FiguraMod.pushProfiler("renderEvent");
        avatar.renderMode = EntityRenderMode.FIRST_PERSON;
        avatar.renderEvent(partialTicks, new FiguraMat4().set(poseStack.last().pose()));
        FiguraMod.popProfiler(3);
    }

    // ★ FirstPerson 부모 — 시선 지연 둘째 회전 바로 뒤(흔들림 셋이 다 곱해지고 팔마다 붙는 변환은 아직).
    //   팔 호출(submitArmWithItem)은 조건부라 빠지는 프레임이 있어 거기에 걸지 않는다. 빛은 바닐라 팔과 같은 값.
    @Inject(method = "submitHandsWithItems", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;rotateDegrees(Lcom/mojang/math/Axis;F)V", ordinal = 1, shift = At.Shift.AFTER))
    private void submitFirstPersonParts(float partialTicks, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, CallbackInfo ci) {
        if (avatar == null || playerState.avatarRenderState == null)
            return;

        AvatarRenderState armed = playerState.avatarRenderState;
        avatar.firstPersonPartsRender(poseStack, submitNodeCollector, Minecraft.getInstance().player, armed.lightCoords, partialTicks);

        // FirstPerson 파츠 안 손 아이템 피벗 — 같은 손 패스에서 바로 꺼낸다(바깥선 0 — 손 패스엔 outline 단계가 없다)
        // 이 자리는 팔 호출(submitArmWithItem)보다 앞이라 같은 프레임에 바닐라 손 아이템을 끌 수 있다
        if (avatar.submitPivotHandItem(ParentType.RightItemPivot, armed.rightHandItemState, submitNodeCollector, armed.lightCoords, 0))
            avatar.fpPivotItemRight = true;
        if (avatar.submitPivotHandItem(ParentType.LeftItemPivot, armed.leftHandItemState, submitNodeCollector, armed.lightCoords, 0))
            avatar.fpPivotItemLeft = true;
    }

    @Inject(method = "submitHandsWithItems", at = @At("RETURN"))
    private void afterSubmitHandsWithItems(float partialTicks, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, CallbackInfo ci) {
        RenderUtils.firstPersonItemPass = false;
        if (avatar == null)
            return;

        FiguraMod.pushProfiler(FiguraMod.MOD_ID);
        FiguraMod.pushProfiler(avatar);
        FiguraMod.pushProfiler("postRenderEvent");
        avatar.postRenderEvent(partialTicks, new FiguraMat4().set(poseStack.last().pose()));
        avatar = null;
        FiguraMod.popProfiler(3);
    }

    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    private void submitArmWithItem(PlayerRenderState playerState, FirstPersonHandsAndItemsRenderState state, float partialTicks, float xRot, InteractionHand hand, float attack, ItemStack itemStack, float inverseArmHeight, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int lightCoords, CallbackInfo ci) {
        if (state.isScoping || avatar == null || avatar.luaRuntime == null)
            return;

        AvatarRenderState avatarRenderState = playerState.avatarRenderState;
        if (avatarRenderState == null)
            return;

        boolean main = hand == InteractionHand.MAIN_HAND;
        HumanoidArm arm = main ? avatarRenderState.mainArm : avatarRenderState.mainArm.getOpposite();
        Boolean armVisible = arm == HumanoidArm.LEFT ? avatar.luaRuntime.renderer.renderLeftArm : avatar.luaRuntime.renderer.renderRightArm;

        boolean willRenderItem = !itemStack.isEmpty();
        boolean willRenderArm = (!willRenderItem && main) || itemStack.is(Items.FILLED_MAP) || (!willRenderItem && state.mainHandItem.is(Items.FILLED_MAP));

        // hide arm
        if (willRenderArm && !willRenderItem && armVisible != null && !armVisible) {
            ci.cancel();
            return;
        }
        // render arm
        if (!willRenderArm && !avatarRenderState.isInvisible && armVisible != null && armVisible) {
            poseStack.pushPose();
            this.submitPlayerArm(poseStack, submitNodeCollector, lightCoords, inverseArmHeight, attack, hand, arm, playerState);
            poseStack.popPose();
        }

        // 손 아이템 피벗(1인칭 월드 · FirstPerson)이 이번 프레임에 이 손 아이템을 그렸으면 바닐라는 그리지 않는다 — 두 번 보이지 않게
        if (willRenderItem && (arm == HumanoidArm.LEFT ? avatar.fpPivotItemLeft : avatar.fpPivotItemRight)) {
            ci.cancel();
            return;
        }

        // hide item
        VanillaModelPart part = arm == HumanoidArm.LEFT ? avatar.luaRuntime.vanilla_model.LEFT_ITEM : avatar.luaRuntime.vanilla_model.RIGHT_ITEM;
        if (willRenderItem && !part.checkVisible()) {
            ci.cancel();
        }
    }
}
