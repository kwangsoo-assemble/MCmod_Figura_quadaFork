package org.figuramc.figura.mixin.render.layers.items;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.effects.SpearAnimations;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.resources.model.cuboid.ItemTransform;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwingAnimationType;
import net.minecraft.world.level.block.AbstractSkullBlock;
import org.figuramc.figura.avatar.Avatar;
import org.figuramc.figura.avatar.AvatarManager;
import org.figuramc.figura.ducks.FiguraItemStackRenderStateExtension;
import org.figuramc.figura.ducks.SkullBlockRendererAccessor;
import org.figuramc.figura.lua.api.world.ItemStackAPI;
import org.figuramc.figura.math.vector.FiguraVec3;
import org.figuramc.figura.model.ParentType;
import org.figuramc.figura.utils.RenderUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
public abstract class ItemInHandLayerMixin<S extends ArmedEntityRenderState, M extends EntityModel<S> & ArmedModel> extends RenderLayer<S, M> {

    @Unique
    private Avatar av;

    public ItemInHandLayerMixin(RenderLayerParent<S, M> renderLayerParent) {
        super(renderLayerParent);
    }

    @Inject(method = "submitArmWithItem", at = @At("HEAD"), cancellable = true)
    protected void renderArmWithItemInject(S state, ItemStackRenderState itemStackRenderState, ItemStack itemStack, HumanoidArm humanoidArm, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int light, CallbackInfo ci) {
        av = AvatarManager.getAvatar(state);

        if (itemStackRenderState.isEmpty())
            return;

        boolean left = humanoidArm == HumanoidArm.LEFT;

        if (!RenderUtils.renderArmItem(av, left, ci))
            return;

        // pivot part
        if (av.pivotPartRender(left ? ParentType.LeftItemPivot : ParentType.RightItemPivot, stack -> {
            final float s = 16f;
            stack.scale(s, s, s);
            stack.rotateDegrees(Axis.XP, -90f);
            figura$vanillaItemMotion(state, itemStack, humanoidArm, stack);
            // Must do this bs manually
            if (((FiguraItemStackRenderStateExtension)itemStackRenderState).figura$getItemStack().getItem() instanceof BlockItem bl && bl.getBlock() instanceof AbstractSkullBlock) {
                Entity entity = AvatarManager.getEntity(state);
                SkullBlockRendererAccessor.setEntity(entity);
                SkullBlockRendererAccessor.setRenderMode(switch (((FiguraItemStackRenderStateExtension) itemStackRenderState).figura$getDisplayContext()) {
                    case FIRST_PERSON_LEFT_HAND -> SkullBlockRendererAccessor.SkullRenderMode.FIRST_PERSON_LEFT_HAND;
                    case FIRST_PERSON_RIGHT_HAND -> SkullBlockRendererAccessor.SkullRenderMode.FIRST_PERSON_RIGHT_HAND;
                    case THIRD_PERSON_LEFT_HAND -> SkullBlockRendererAccessor.SkullRenderMode.THIRD_PERSON_LEFT_HAND;
                    case THIRD_PERSON_RIGHT_HAND -> SkullBlockRendererAccessor.SkullRenderMode.THIRD_PERSON_RIGHT_HAND;
                    default -> left ? SkullBlockRendererAccessor.SkullRenderMode.THIRD_PERSON_LEFT_HAND // should never happen
                            : SkullBlockRendererAccessor.SkullRenderMode.THIRD_PERSON_RIGHT_HAND;
                });
            }

            // sorta have to do this manually otherwise itemRenderEvent isn't called
            FiguraItemStackRenderStateExtension ext = (FiguraItemStackRenderStateExtension) itemStackRenderState;
            ItemTransform transform = ext.figura$getItemTransform();

            if (!av.itemRenderEvent(ItemStackAPI.verify(ext.figura$getItemStack()),
                    ext.figura$getDisplayContext().name(), FiguraVec3.fromVec3f(transform.translation()),
                    FiguraVec3.of(transform.rotation().z(), transform.rotation().y(), transform.rotation().x()), FiguraVec3.fromVec3f(transform.scale()),
                    ext.figura$isLeftHanded(), stack, submitNodeCollector, light, OverlayTexture.NO_OVERLAY)
            )
                itemStackRenderState.submit(stack, submitNodeCollector, light, OverlayTexture.NO_OVERLAY, av.pivotOutlineOr(state.outlineColor));
        })) {
            ci.cancel();
        }
    }

    // 바닐라가 팔과 따로 아이템에만 거는 모션(창 찌르기 · 겨누기) — 피벗 자리에도 똑같이 건다
    @Unique
    private void figura$vanillaItemMotion(S state, ItemStack itemStack, HumanoidArm arm, PoseStack stack) {
        if (av.luaRuntime != null && !av.luaRuntime.renderer.vanillaItemMotion)
            return;
        if (state.currentSwing != null && state.currentSwing.hand().asArm(state.mainArm) == arm && state.currentSwing.animation().type() == SwingAnimationType.STAB)
            SpearAnimations.thirdPersonAttackItem(state, stack);
        float ticksUsingItem = state.ticksUsingItem(arm);
        if (ticksUsingItem != 0f)
            (arm == HumanoidArm.RIGHT ? state.rightArmPose : state.leftArmPose).animateUseItem(state, stack, ticksUsingItem, arm, itemStack);
    }

    @WrapOperation(method = "submitArmWithItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/item/ItemStackRenderState;submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;III)V"))
    private void figuraItemEvent(ItemStackRenderState instance, PoseStack poseStack, SubmitNodeCollector submitNodeCollector, int lightCoords, int overlayCoords, int outlineColor, Operation<Void> original, @Local(argsOnly = true) S armedState) {
        ItemStack stack = ((FiguraItemStackRenderStateExtension)instance).figura$getItemStack();
        Entity entity = AvatarManager.getEntity(armedState);
        if (av != null && stack != null && entity != null && stack.getItem() instanceof BlockItem bl && bl.getBlock() instanceof AbstractSkullBlock sk) {
            SkullBlockRendererAccessor.setEntity(entity);
            SkullBlockRendererAccessor.setRenderMode(switch (((FiguraItemStackRenderStateExtension) instance).figura$getDisplayContext()) {
                case FIRST_PERSON_LEFT_HAND -> SkullBlockRendererAccessor.SkullRenderMode.FIRST_PERSON_LEFT_HAND;
                case FIRST_PERSON_RIGHT_HAND -> SkullBlockRendererAccessor.SkullRenderMode.FIRST_PERSON_RIGHT_HAND;
                case THIRD_PERSON_LEFT_HAND -> SkullBlockRendererAccessor.SkullRenderMode.THIRD_PERSON_LEFT_HAND;
                case THIRD_PERSON_RIGHT_HAND -> SkullBlockRendererAccessor.SkullRenderMode.THIRD_PERSON_RIGHT_HAND;
                default -> ((FiguraItemStackRenderStateExtension) instance).figura$isLeftHanded() ? SkullBlockRendererAccessor.SkullRenderMode.THIRD_PERSON_LEFT_HAND // should never happen
                        : SkullBlockRendererAccessor.SkullRenderMode.THIRD_PERSON_RIGHT_HAND;
            });
        }
        ItemTransform transform = ((FiguraItemStackRenderStateExtension)instance).figura$getItemTransform();

        if (av == null || !av.itemRenderEvent(ItemStackAPI.verify(stack), ((FiguraItemStackRenderStateExtension) instance).figura$getDisplayContext().name(),
                FiguraVec3.fromVec3f(transform.translation()), FiguraVec3.of(transform.rotation().z(), transform.rotation().y(), transform.rotation().x()),
                FiguraVec3.fromVec3f(transform.scale()), ((FiguraItemStackRenderStateExtension) instance).figura$isLeftHanded(),
                poseStack, submitNodeCollector, lightCoords, overlayCoords)
        ) {
            // 그 팔 파츠가 발광 중이면 손 아이템도 그 색으로(피벗이 없을 때)
            int armGlow = 0;
            if (av != null && av.renderer != null) {
                boolean leftHand = switch (((FiguraItemStackRenderStateExtension) instance).figura$getDisplayContext()) {
                    case THIRD_PERSON_LEFT_HAND, FIRST_PERSON_LEFT_HAND -> true;
                    default -> false;
                };
                armGlow = av.renderer.findVanillaPartGlow(leftHand ? ParentType.LeftArm : ParentType.RightArm);
            }
            original.call(instance, poseStack, submitNodeCollector, lightCoords, overlayCoords, armGlow != 0 ? armGlow : outlineColor);
        }
    }
}

// ════ 설명 ════
// [figura$vanillaItemMotion] 왜: 바닐라 submitArmWithItem 은 손 자리로 옮긴 뒤 아이템에만 회전 · 밀기를 더 건다(SpearAnimations).
//   피벗 길은 그 함수를 HEAD 에서 끊으므로 팔만 움직이고 창은 손에 굳어 있었다.
//   피벗 행렬(위 +Y)에 X -90° 를 돌린 축은 바닐라의 scale(-1,-1,1) · X -90° · Y 180° 축과 같아서 그대로 부른다.
//   자기 공격 애니로 피벗을 움직이는 아바타는 renderer:setVanillaItemMotion(false) 로 끈다.
