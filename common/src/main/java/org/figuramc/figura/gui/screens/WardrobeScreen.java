package org.figuramc.figura.gui.screens;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.*;
import org.figuramc.figura.FiguraMod;
import org.figuramc.figura.avatar.Avatar;
import org.figuramc.figura.avatar.AvatarManager;
import org.figuramc.figura.avatar.local.LocalAvatarFetcher;
import org.figuramc.figura.avatar.local.LocalAvatarLoader;
import org.figuramc.figura.backend2.NetworkStuff;
import org.figuramc.figura.commands.ReloadCommand;
import org.figuramc.figura.config.Configs;
import org.figuramc.figura.gui.FiguraToast;
import org.figuramc.figura.gui.widgets.*;
import org.figuramc.figura.gui.widgets.lists.AvatarList;
import org.figuramc.figura.utils.FiguraIdentifier;
import org.figuramc.figura.utils.FiguraText;
import org.figuramc.figura.utils.IOUtils;
import org.figuramc.figura.utils.TextUtils;
import org.figuramc.figura.utils.ui.UIHelper;

import java.nio.file.Path;
import java.util.List;

public class WardrobeScreen extends AbstractPanelScreen {

    private Label panic;

    private Button upload, reload, delete, back;
    private ContextMenu reloadMenu;
    private Button reloadSelf, reloadAll;

    public WardrobeScreen(Screen parentScreen) {
        super(parentScreen, FiguraText.of("gui.panels.title.wardrobe"));
    }

    private AvatarInfoWidget infoWidget;

    @Override
    protected void init() {
        super.init();

        // screen
        Minecraft minecraft = Minecraft.getInstance();
        int middle = width / 2;
        int panels = getPanels();

        int modelBgSize = Math.min(width - panels * 2 - 16, height - 96);
        panels = Math.max((width - modelBgSize) / 2 - 8, panels);

        // -- left -- // 

        AvatarList avatarList = new AvatarList(4, 28, panels, height - 32, this);
        addRenderableWidget(avatarList);

        // -- middle -- // 

        // model
        int entitySize = 11 * modelBgSize / 29;
        int entityX = middle - modelBgSize / 2;
        int entityY = this.height / 2 - modelBgSize / 2;

        EntityPreview entity = new EntityPreview(entityX, entityY, modelBgSize, modelBgSize, entitySize, -15f, 30f, minecraft.player, this);
        addRenderableWidget(entity);

        int buttX = entity.getX() + entity.getWidth() / 2;
        int buttY = entity.getY() + entity.getHeight() + 4;
        // 네 버튼의 중심 사이 — 창이 좁으면 미리보기 폭 안으로 좁힌다(버튼 폭 24 아래로는 안 간다)
        int gap = Math.max(24, Math.min(40, (modelBgSize - 24) / 3));
        int left = buttX - 12 - gap * 3 / 2;

        // upload
        addRenderableWidget(upload = new Button(left, buttY, 24, 24, 0, 0, 24, FiguraIdentifier.of("textures/gui/upload.png"), 72, 24, FiguraText.of("gui.wardrobe.upload.tooltip"), button -> uploadAvatar()));
        upload.setActive(false);

        // 다시 불러오기 — 셋 중 하나를 고르는 목록이 뜬다
        addRenderableWidget(reload = new Button(left + gap, buttY, 24, 24, 0, 0, 24, FiguraIdentifier.of("textures/gui/reload.png"), 72, 24, FiguraText.of("gui.wardrobe.reload_menu.tooltip"), button -> showReloadMenu()));
        reloadMenu = new ContextMenu(reload);
        reloadSelf = reloadMenu.addAction(FiguraText.of("gui.wardrobe.reload_self.tooltip"), null, button -> ReloadCommand.reloadSelf());
        reloadAll = reloadMenu.addAction(FiguraText.of("gui.wardrobe.reload_all.tooltip"), null, button -> ReloadCommand.reloadAll());
        reloadMenu.addAction(FiguraText.of("gui.wardrobe.reload.tooltip"), null, button -> reloadFromCloud());

        // 선택 해제 — 그림 칸이 20 이라 24 자리 가운데에 놓는다
        addRenderableWidget(new Button(left + gap * 2 + 2, buttY + 2, 20, 20, 0, 0, 20, FiguraIdentifier.of("textures/gui/unselect.png"), 60, 20, FiguraText.of("gui.wardrobe.unselect.tooltip"), button -> AvatarList.unselect()));

        // delete
        addRenderableWidget(delete = new Button(left + gap * 3, buttY, 24, 24, 0, 0, 24, FiguraIdentifier.of("textures/gui/delete.png"), 72, 24, FiguraText.of("gui.wardrobe.delete.tooltip"), button -> NetworkStuff.deleteAvatar()));
        delete.setActive(false);

        StatusWidget statusWidget = new StatusWidget(entity.getX() + entity.getWidth() - 64, 0, 64);
        statusWidget.setY(entity.getY() - statusWidget.getHeight() - 4);
        UIHelper.addRenderableOnly(this, statusWidget);

        UIHelper.addRenderableOnly(this, new LoadingErrorWidget(statusWidget.getX() - 18, statusWidget.getY(), 14));

        // -- bottom -- // 

        // version
        MutableComponent versionText = FiguraText.of().append(" " + FiguraMod.VERSION.noBuildString()).withStyle(ChatFormatting.ITALIC);
        Label version = new Label(versionText, middle, this.height - 4, TextUtils.Alignment.CENTER);
        addRenderableWidget(version);
        version.setAlpha(0x33);
        version.setY(version.getRawY() - version.getHeight());

        int rightSide = Math.min(panels, 134);

        // back
        back = new Button(width - rightSide - 4, height - 24, rightSide, 20, FiguraText.of("gui.done"), null, bx -> onClose());
        addRenderableWidget(back);

        // -- right side -- //

        rightSide = panels / 2 + 52;

        // avatar settings
        Button avatarSettings;
        addRenderableWidget(avatarSettings = new Button(
                this.width - rightSide, 28, 24, 24,
                0, 0, 24,
                FiguraIdentifier.of("textures/gui/avatar_settings.png"),
                72, 24,
                FiguraText.of("gui.avatar_settings.tooltip").append("\n").append(FiguraText.of("gui.not_available_yet").withStyle(ChatFormatting.RED)),
                bx -> {}
        ));
        avatarSettings.setActive(false);

        // sounds
        Button sounds = new Button(this.width - rightSide + 36, 28, 24, 24, 0, 0, 24, FiguraIdentifier.of("textures/gui/sound.png"), 72, 24, FiguraText.of("gui.wardrobe.sound.tooltip"),
                button -> Minecraft.getInstance().gui.setScreen(new SoundScreen(this))
        );
        addRenderableWidget(sounds);

        // keybinds
        Button keybinds = new Button(this.width - rightSide + 72, 28, 24, 24, 0, 0, 24, FiguraIdentifier.of("textures/gui/keybind.png"), 72, 24, FiguraText.of("gui.wardrobe.keybind.tooltip"),
                button -> Minecraft.getInstance().gui.setScreen(new KeybindScreen(this))
        );
        addRenderableWidget(keybinds);

        // avatar metadata
        UIHelper.addRenderableOnly(this, infoWidget = new AvatarInfoWidget(this.width - panels - 4, 56, panels, back.getY() - 60));
        infoWidget.tick();

        // panic warning - always added last, on top
        addRenderableWidget(panic = new Label(
                FiguraText.of("gui.panic", Configs.PANIC_BUTTON.keyBind.getTranslatedKeyMessage()).withStyle(ChatFormatting.YELLOW),
                middle, version.getRawY(), TextUtils.Alignment.CENTER, 0)
        );
        panic.setY(panic.getRawY() - panic.getHeight());
        panic.setVisible(false);
    }

    private int getPanels() {
        return Math.min(width / 3, 256) - 8;
    }

    private void uploadAvatar() {
        Avatar avatar = AvatarManager.getAvatarForPlayer(FiguraMod.getLocalPlayerUUID());
        try {
            LocalAvatarLoader.loadAvatar(null, null);
        } catch (Exception ignored) {}
        NetworkStuff.uploadAvatar(avatar);
        AvatarList.selectedEntry = null;
    }

    private void reloadFromCloud() {
        AvatarManager.clearAvatars(FiguraMod.getLocalPlayerUUID());
        try {
            LocalAvatarLoader.loadAvatar(null, null);
        } catch (Exception ignored) {}
        AvatarManager.localUploaded = true;
        AvatarList.selectedEntry = null;
    }

    // 버튼 바로 위 가운데에 띄운다 — 버튼 줄을 가리지 않는다
    private void showReloadMenu() {
        reloadMenu.setX(reload.getX() + (reload.getWidth() - reloadMenu.getWidth()) / 2);
        reloadMenu.setY(reload.getY() - reloadMenu.getHeight());
        reloadMenu.setVisible(true);
        UIHelper.setContext(reloadMenu);
    }

    // 목록이 떠 있을 때 버튼을 다시 누르면 닫기만 한다(그냥 두면 닫힌 뒤 같은 클릭이 버튼에 닿아 다시 열린다)
    @Override
    public boolean contextMenuClick(MouseButtonEvent event, boolean bl) {
        boolean onButton = contextMenu == reloadMenu && reloadMenu.isVisible()
                && UIHelper.isMouseOver(reload.getX(), reload.getY(), reload.getWidth(), reload.getHeight(), event.x(), event.y(), true);
        return super.contextMenuClick(event, bl) || onButton;
    }

    @Override
    public void tick() {
        // children tick
        super.tick();

        // panic visible
        panic.setVisible(AvatarManager.panic);

        // 단축키처럼 패닉 중에는 안 먹는다
        reloadSelf.setActive(!AvatarManager.panic);
        reloadAll.setActive(!AvatarManager.panic);

        // backend buttons
        Avatar avatar = null;
        upload.setActive(NetworkStuff.canUpload()
                && !AvatarManager.localUploaded
                && (avatar = AvatarManager.getAvatarForPlayer(FiguraMod.getLocalPlayerUUID())) != null
                && avatar.nbt != null
                && avatar.loaded
                && (!avatar.scriptError || Configs.ALLOW_UPLOADING_ERRORED_AVATARS.value));
        boolean isErrorBlockingUpload = avatar != null && avatar.scriptError && !Configs.ALLOW_UPLOADING_ERRORED_AVATARS.value;
        upload.setTooltip(
                isErrorBlockingUpload
                        ? FiguraText.of("gui.wardrobe.upload.errored", avatar.errorText).withStyle(ChatFormatting.RED)
                        : NetworkStuff.canUpload()
                        ? FiguraText.of("gui.wardrobe.upload.tooltip")
                        : FiguraText.of("gui.wardrobe.upload.tooltip").append("\n\n").append(FiguraText.of("gui.wardrobe.server_cloud_off").withStyle(ChatFormatting.GRAY))
        );
        delete.setActive(NetworkStuff.canUpload() && AvatarManager.localUploaded);

        infoWidget.tick();
    }

    @Override
    public void removed() {
        super.removed();
        LocalAvatarFetcher.save();
    }

    @Override
    public void onFilesDrop(List<Path> paths) {
        super.onFilesDrop(paths);

        StringBuilder packs = new StringBuilder();
        for (int i = 0; i < paths.size(); i++) {
            if (i > 0)
                packs.append("\n");
            packs.append(IOUtils.getFileNameOrEmpty(paths.get(i)));
        }

        this.minecraft.gui.setScreen(new FiguraConfirmScreen(confirmed -> {
            if (confirmed) {
                try {
                    LocalAvatarFetcher.loadExternal(paths);
                    FiguraToast.sendToast(FiguraText.of("toast.wardrobe_copy.success", paths.size()));
                } catch (Exception e) {
                    FiguraToast.sendToast(FiguraText.of("toast.wardrobe_copy.error"), FiguraToast.ToastType.ERROR);
                    FiguraMod.LOGGER.error("Failed to copy files", e);
                }
            }
            this.minecraft.gui.setScreen(this);
        }, FiguraText.of("gui.wardrobe.drop_files"), packs.toString(), this));
    }
}
