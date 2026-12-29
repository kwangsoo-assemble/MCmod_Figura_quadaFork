package org.figuramc.figura.gui.screens;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.figuramc.figura.avatar.AvatarManager;
import org.figuramc.figura.avatar.local.LocalAvatarFetcher;
import org.figuramc.figura.gui.FiguraToast;
import org.figuramc.figura.gui.widgets.Button;
import org.figuramc.figura.gui.widgets.EntityPreview;
import org.figuramc.figura.gui.widgets.Label;
import org.figuramc.figura.utils.ui.UIHelper;
import org.figuramc.figura.gui.widgets.PanelSelectorWidget;
import org.figuramc.figura.gui.widgets.AvatarInfoWidget;
import org.figuramc.figura.gui.widgets.lists.AvatarList;
import org.figuramc.figura.utils.FiguraText;
import org.figuramc.figura.utils.TextUtils;

import java.nio.file.Path;
import java.util.UUID;

/**
 * 남 세팅용 옷장 (2026-10-23 · 하네스 mc_repositories M42) — 다른 플레이어에게 로컬 아바타를 입히고 고정한다({@code /figura nonhost_load} 의 화면판).
 * 다른 플레이어를 보고 팝업 키를 누르면 열린다(리플레이 · 싱글 · 멀티 · FSB 멀티 · M85 — 옛 디버그 막대기 우클릭 진입은 지웠다).
 * 위쪽 탭 막대 · 업로드 · 삭제 · 버전 같은 내 아바타용 부품은 없다. 바뀐 아바타는 <b>내 화면에서만</b> 보인다.
 * 고정이 풀리면 — 리플레이면 애드온이 녹화 당시 아바타를 다시 걸고, 그 밖이면 네트워크 아바타로 돌아간다.
 * «서버에서 다시 불러오기» 는 고정을 풀고, 고정이 없었으면 그 사람 아바타를 서버에서 새로 받는다(옛 팝업 메뉴 «다시 불러오기» 몫).
 */
public class NonhostWardrobeScreen extends AbstractPanelScreen {

    private final Player target;
    private final UUID targetId;
    private Label pinState;

    private static final int HEADER = 24;

    public NonhostWardrobeScreen(Screen parentScreen, Player target) {
        super(parentScreen, FiguraText.of("gui.nonhost_wardrobe.title", target.getName()));
        this.target = target;
        this.targetId = target.getUUID();
    }

    @Override
    public Class<? extends Screen> getSelectedPanel() {
        return WardrobeScreen.class;
    }

    @Override
    protected void init() {
        super.init();

        // 위쪽 탭 막대는 없다 — 패널 화면 틀(배경 · 겹침 메뉴 · 툴팁)만 빌린다
        removeWidget(panels);

        int middle = width / 2;
        int panels = Math.min(width / 3, 256) - 8;
        int modelBgSize = Math.min(width - panels * 2 - 16, height - 96);
        panels = Math.max((width - modelBgSize) / 2 - 8, panels);

        // -- left -- //

        addRenderableWidget(new AvatarList(4, 28, panels, height - 32, this, new TargetPicker()));

        // -- middle -- //

        int entitySize = 11 * modelBgSize / 29;
        int entityX = middle - modelBgSize / 2;
        int entityY = this.height / 2 - modelBgSize / 2;
        addRenderableWidget(new EntityPreview(entityX, entityY, modelBgSize, modelBgSize, entitySize, -15f, 30f, target, this));

        int entityBottom = entityY + modelBgSize;
        int buttonY = height - 24;

        // 글은 미리보기 폭 안에서 줄을 바꾼다 — 넘치면 왼쪽 목록을 덮는다
        addRenderableWidget(new Label(getTitle(), middle, 8, TextUtils.Alignment.CENTER));
        Label note = new Label(FiguraText.of("gui.nonhost_wardrobe.note"), middle, (HEADER + entityY) / 2, modelBgSize, true, TextUtils.Alignment.CENTER);
        note.centerVertically = true;
        addRenderableWidget(note);
        pinState = new Label(Component.empty(), middle, (entityBottom + buttonY) / 2, modelBgSize, true, TextUtils.Alignment.CENTER);
        pinState.centerVertically = true;
        addRenderableWidget(pinState);

        addRenderableWidget(new Button(entityX, buttonY, modelBgSize, 20,
                FiguraText.of("gui.nonhost_wardrobe.reload"), FiguraText.of("gui.nonhost_wardrobe.reload.tooltip"), bx -> reloadFromServer()));

        // -- right -- //

        AvatarInfoWidget info = new AvatarInfoWidget(width - panels - 4, 28, panels, buttonY - 32, targetId);
        UIHelper.addRenderableOnly(this, info);
        info.tick();

        int doneWidth = Math.min(panels, 134);
        addRenderableWidget(new Button(width - doneWidth - 4, buttonY, doneWidth, 20, FiguraText.of("gui.done"), null, bx -> onClose()));

        updatePinState();
    }

    // 위쪽 띠 — 내 옷장의 탭 막대와 같은 바탕
    @Override
    public void renderBackground(GuiGraphicsExtractor gui, float delta) {
        super.renderBackground(gui, delta);
        UIHelper.blitSliced(gui, 0, 0, width, HEADER, 0f, 0f, 15, 15, 15, 15, PanelSelectorWidget.BACKGROUND);
    }

    @Override
    public void tick() {
        super.tick();
        updatePinState();
    }

    private void updatePinState() {
        // 지금 대상에게 걸린 것 — 손(이 옷장 · nonhost_load) · 리플레이 · 네트워크
        String state = switch (AvatarManager.getPinSource(targetId)) {
            case PATH -> "gui.nonhost_wardrobe.picked";
            case DATA -> "gui.nonhost_wardrobe.pinned_data";
            case NONE -> "gui.nonhost_wardrobe.unpinned";
        };
        if (pinState != null)
            pinState.setText(FiguraText.of(state));
    }

    // 고정이 있으면 푼다(unpin 이 아바타를 지워 다음 렌더에 서버 · 리플레이 아바타가 다시 걸린다) ·
    // 없으면 reloadAvatar — 고정된 사람에게 reloadAvatar 를 먼저 부르면 로컬 경로를 다시 읽을 뿐 서버로 안 간다
    private void reloadFromServer() {
        if (!AvatarManager.unpinAvatar(targetId))
            AvatarManager.reloadAvatar(targetId);
        FiguraToast.sendToast(FiguraText.of("toast.nonhost_reload", target.getName()));
    }

    private class TargetPicker implements AvatarList.Picker {
        @Override
        public boolean isSelected(LocalAvatarFetcher.AvatarPath avatar) {
            Path pinned = AvatarManager.getPinnedPath(targetId);
            return pinned != null && (pinned.equals(avatar.getPath()) || pinned.equals(avatar.getTheActualPathForThis()));
        }

        @Override
        public void pick(LocalAvatarFetcher.AvatarPath avatar) {
            AvatarManager.loadLocalAvatarFor(targetId, avatar.getPath());
        }
    }
}
