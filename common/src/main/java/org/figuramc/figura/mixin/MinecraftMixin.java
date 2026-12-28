package org.figuramc.figura.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.Options;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.figuramc.figura.FiguraMod;
import org.figuramc.figura.avatar.Avatar;
import org.figuramc.figura.avatar.AvatarManager;
import org.figuramc.figura.backend2.FSB;
import org.figuramc.figura.config.Configs;
import org.figuramc.figura.gui.ActionWheel;
import org.figuramc.figura.gui.FiguraToast;
import org.figuramc.figura.gui.PopupMenu;
import org.figuramc.figura.gui.screens.WardrobeScreen;
import org.figuramc.figura.lua.FiguraLuaPrinter;
import org.figuramc.figura.utils.EntityUtils;
import org.figuramc.figura.utils.FiguraText;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Mixin(Minecraft.class)
public abstract class MinecraftMixin {

    @Shadow @Final public MouseHandler mouseHandler;
    @Shadow @Final public Options options;
    @Shadow public LocalPlayer player;

    // @Shadow public abstract void setScreen(@Nullable Screen screen);
    @Final
    @Shadow public Gui gui;
    @Shadow public abstract Entity getCameraEntity();

    @Shadow private volatile boolean running;

    @Unique
    private boolean scriptMouseUnlock = false;

    @Inject(at = @At("RETURN"), method = "handleKeybinds")
    private void handleKeybinds(CallbackInfo ci) {
        // don't handle keybinds on panic
        if (AvatarManager.panic)
            return;

        // reload avatar button
        if (Configs.RELOAD_BUTTON.keyBind.consumeClick()) {
            AvatarManager.reloadAvatar(FiguraMod.getLocalPlayerUUID());
            FiguraToast.sendToast(FiguraText.of("toast.reload"));
        }

        // 모두 다시 불러오기 — /figura reload all 과 같다(권한 화면의 버튼이 없어져 단축키로 둔다)
        if (Configs.RELOAD_ALL_BUTTON.keyBind.consumeClick()) {
            AvatarManager.clearAllAvatars();
            FiguraToast.sendToast(FiguraText.of("toast.reload_all"));
        }

        // wardrobe button
        if (Configs.WARDROBE_BUTTON.keyBind.consumeClick())
            this.gui.setScreen(new WardrobeScreen(null));

        // action wheel button
        Boolean wheel = null;
        if (Configs.ACTION_WHEEL_MODE.value % 2 == 1) {
            if (Configs.ACTION_WHEEL_BUTTON.keyBind.consumeClick())
                wheel = !ActionWheel.isEnabled();
        } else if (Configs.ACTION_WHEEL_BUTTON.keyBind.isDown()) {
            wheel = true;
        } else if (ActionWheel.isEnabled()) {
            wheel = false;
        }
        if (wheel != null) {
            if (wheel) {
                ActionWheel.setEnabled(true);
                this.mouseHandler.releaseMouse();
            } else {
                if (Configs.ACTION_WHEEL_MODE.value >= 2)
                    ActionWheel.execute(ActionWheel.getSelected(), true);
                ActionWheel.setEnabled(false);
                this.mouseHandler.grabMouse();
            }
        }

        // 팝업 키 — 바라보는 다른 플레이어의 남 세팅용 옷장(M85 · 0.1.6.26). 팝업 메뉴(취소 · 다시 불러오기)는 진입만 끊었다:
        // 다시 불러오기는 옷장의 «서버에서 다시 불러오기» 와 로컬 아바타 다시 고르기가 맡는다.
        // 누르는 순간 한 번 · 아무도 안 보고 누르면 아무 일 없음(3인칭 내 몸에도 안 연다 — 내 아바타는 다시 불러오기 키 · 옷장)
        // 상호작용 패킷은 보내지 않는다 — 리플레이(Replay Viewer) · 싱글 · 멀티 · FSB 멀티 모두. 옛 디버그 막대기 우클릭 진입은 지웠다(바닐라로)
        if (Configs.POPUP_BUTTON.keyBind.consumeClick()) {
            Entity target = FiguraMod.extendedPickEntity;
            if (this.player != null && target instanceof Player p && p != this.player && !target.isInvisibleTo(this.player))
                this.gui.setScreen(new org.figuramc.figura.gui.screens.NonhostWardrobeScreen(null, p));
        }

        // unlock cursor :p
        Avatar avatar = AvatarManager.getAvatarForPlayer(FiguraMod.getLocalPlayerUUID());
        if (avatar != null && avatar.luaRuntime != null && avatar.luaRuntime.host.unlockCursor) {
            this.mouseHandler.releaseMouse();
            scriptMouseUnlock = true;
        } else if (scriptMouseUnlock) {
            this.mouseHandler.grabMouse();
            scriptMouseUnlock = false;
        }
    }

    @Inject(at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;getInventory()Lnet/minecraft/world/entity/player/Inventory;"), method = "handleKeybinds", locals = LocalCapture.CAPTURE_FAILSOFT)
    private void handleHotbarSlots(CallbackInfo ci, int i) {
        if (PopupMenu.isEnabled())
            PopupMenu.hotbarKeyPressed(i);
        if (ActionWheel.isEnabled())
            ActionWheel.hotbarKeyPressed(i);
    }

    @Inject(at = @At("RETURN"), method = "clearClientLevel")
    private void clearLevel(Screen screen, CallbackInfo ci) {
        AvatarManager.resetPinsAndLock(); // 월드(리플레이 포함)를 나가면 nonhost_load pin · netlock 이 풀린다
        AvatarManager.clearAllAvatars();
        FiguraLuaPrinter.clearPrintQueue();
        org.figuramc.figura.serverdata.ServerDataStore.clear(); // server_data — 월드(리플레이 포함)를 나가면 비운다
    }

    @Inject(at = @At("HEAD"), method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V")
    private void onDisconnect(Screen screen, boolean keepResourcePacks, boolean stopSound, CallbackInfo ci) {
        FSB.instance().onDisconnect();
    }

    // ⚠ 바닐라 disconnect 는 clearClientLevel 을 부르지 않는다(그쪽은 서버의 재설정 단계만) — 여기서 안 비우면 나갈 때마다 아바타가 메모리에 남는다
    @Inject(at = @At("RETURN"), method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;ZZ)V")
    private void afterDisconnect(Screen screen, boolean keepResourcePacks, boolean stopSound, CallbackInfo ci) {
        AvatarManager.leaveWorld(this.running);
        FiguraLuaPrinter.clearPrintQueue();
    }

    @Inject(at = @At("HEAD"), method = "runTick")
    private void preTick(boolean tick, CallbackInfo ci) {
        Avatar.animFrame++;
        AvatarManager.executeAll("applyBBAnimations", avatar -> {
            long perf = org.figuramc.figura.utils.PerfProbe.start();
            long alloc = org.figuramc.figura.utils.PerfProbe.allocStart();
            avatar.applyAnimations();
            org.figuramc.figura.utils.PerfProbe.allocStop(avatar, alloc);
            org.figuramc.figura.utils.PerfProbe.stop(avatar, org.figuramc.figura.utils.PerfProbe.Slot.ANIM, perf);
        });
    }

    @Inject(at = @At("RETURN"), method = "runTick")
    private void afterTick(boolean tick, CallbackInfo ci) {
        AvatarManager.executeAll("clearBBAnimations", Avatar::clearAnimations);
    }

    @Inject(at = @At("RETURN"), method = "tick")
    private void startTick(CallbackInfo ci) {
        FiguraMod.pushProfiler(FiguraMod.MOD_ID);
        FiguraMod.tick();
        FiguraMod.popProfiler();
    }

    @Inject(method = "pick(F)V", at = @At("RETURN"))
    private void pick(float tickDelta, CallbackInfo ci) {
        FiguraMod.pushProfiler(FiguraMod.MOD_ID);
        FiguraMod.pushProfiler("extendedPick");
        FiguraMod.extendedPickEntity = EntityUtils.getViewedEntity(32);
        FiguraMod.popProfiler(2);
    }
}
