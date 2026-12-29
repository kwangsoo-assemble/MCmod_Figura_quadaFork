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
import org.figuramc.figura.gui.widgets.IconButton;
import org.figuramc.figura.utils.FiguraIdentifier;
import org.figuramc.figura.utils.FiguraText;
import org.figuramc.figura.utils.TextUtils;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * 남 세팅용 옷장 (2026-10-23 · 하네스 mc_repositories M42) — 다른 플레이어에게 로컬 아바타를 입히고 고정한다({@code /figura nonhost_load} 의 화면판).
 * 다른 플레이어를 보고 팝업 키를 누르면 열린다(리플레이 · 싱글 · 멀티 · FSB 멀티 · M85 — 옛 디버그 막대기 우클릭 진입은 지웠다).
 * 위쪽은 대상 이름 탭 하나 · 양옆 화살표로 다른 플레이어로 바꾼다(나를 뺀, 지금 이 클라에 불러와진 플레이어 · 이름순).
 * 업로드 · 삭제 · 버전 같은 내 아바타용 부품은 없다. 바뀐 아바타는 <b>내 화면에서만</b> 보인다.
 * 고정이 풀리면 — 리플레이면 애드온이 녹화 당시 아바타를 다시 걸고, 그 밖이면 네트워크 아바타로 돌아간다.
 * «서버에서 다시 불러오기» 는 고정을 풀고, 고정이 없었으면 그 사람 아바타를 서버에서 새로 받는다(옛 팝업 메뉴 «다시 불러오기» 몫).
 */
public class NonhostWardrobeScreen extends AbstractPanelScreen {

    private Player target;
    private UUID targetId;

    private IconButton tab;
    private Button previous, next;
    private EntityPreview preview;
    private AvatarInfoWidget info;
    private Label pinState;

    private static final int HEADER = 24, TAB_WIDTH = 140;

    public NonhostWardrobeScreen(Screen parentScreen, Player target) {
        super(parentScreen, titleOf(target));
        this.target = target;
        this.targetId = target.getUUID();
    }

    private static Component titleOf(Player player) {
        return FiguraText.of("gui.nonhost_wardrobe.title", player.getName());
    }

    @Override
    public Component getTitle() {
        return titleOf(target);
    }

    // 화면은 그대로 두고 대상만 바꾼다 — 검색어 · 목록 자리 · 미리보기 각도가 남는다
    private void setTarget(Player player) {
        target = player;
        targetId = player.getUUID();
        tab.setMessage(titleOf(player));
        preview.setEntity(player);
        info.setOwner(targetId);
        updatePinState();
        updateArrows();
    }

    // step 만큼 옆 플레이어 — 바꿀 사람이 없으면 null
    private Player neighbor(int step) {
        if (minecraft.level == null)
            return null;
        List<Player> players = new ArrayList<>(minecraft.level.players());
        players.removeIf(p -> p == minecraft.player);
        players.sort(Comparator.comparing((Player p) -> p.getName().getString(), String.CASE_INSENSITIVE_ORDER).thenComparing(Player::getUUID));

        int current = -1;
        for (int i = 0; i < players.size(); i++)
            if (players.get(i).getUUID().equals(targetId))
                current = i;
        if (players.isEmpty() || current >= 0 && players.size() == 1)
            return null;
        // 대상이 나갔으면 첫 사람부터
        return players.get(current < 0 ? 0 : Math.floorMod(current + step, players.size()));
    }

    private void switchTarget(int step) {
        Player player = neighbor(step);
        if (player != null)
            setTarget(player);
    }

    private void updateArrows() {
        Player left = neighbor(-1), right = neighbor(1);
        previous.setActive(left != null);
        previous.setTooltip(left == null ? null : left.getName());
        next.setActive(right != null);
        next.setTooltip(right == null ? null : right.getName());
    }

    @Override
    public Class<? extends Screen> getSelectedPanel() {
        return WardrobeScreen.class;
    }

    @Override
    protected void init() {
        super.init();

        // 탭 막대 대신 대상 이름 탭 하나 — 패널 화면 틀(배경 · 겹침 메뉴 · 툴팁)만 빌린다
        removeWidget(panels);

        int middle = width / 2;
        int panels = Math.min(width / 3, 256) - 8;
        int modelBgSize = Math.min(width - panels * 2 - 16, height - 96);
        panels = Math.max((width - modelBgSize) / 2 - 8, panels);

        // -- top -- //

        int tabX = middle - TAB_WIDTH / 2;
        addRenderableWidget(tab = PanelSelectorWidget.createTitleTab(tabX, TAB_WIDTH, getTitle(), PanelSelectorWidget.PanelIcon.WARDROBE));
        addRenderableWidget(previous = new Button(tabX - 24, 1, 20, 20, 0, 0, 20, FiguraIdentifier.of("textures/gui/player_prev.png"), 60, 20, null, bx -> switchTarget(-1)));
        addRenderableWidget(next = new Button(tabX + TAB_WIDTH + 4, 1, 20, 20, 0, 0, 20, FiguraIdentifier.of("textures/gui/player_next.png"), 60, 20, null, bx -> switchTarget(1)));

        // -- left -- //

        addRenderableWidget(new AvatarList(4, 28, panels, height - 32, this, new TargetPicker()));

        // -- middle -- //

        int entitySize = 11 * modelBgSize / 29;
        int entityX = middle - modelBgSize / 2;
        int entityY = this.height / 2 - modelBgSize / 2;
        addRenderableWidget(preview = new EntityPreview(entityX, entityY, modelBgSize, modelBgSize, entitySize, -15f, 30f, target, this));

        int entityBottom = entityY + modelBgSize;
        int buttonY = height - 24;

        // 글은 미리보기 폭 안에서 줄을 바꾼다 — 넘치면 왼쪽 목록을 덮는다
        Label note = new Label(FiguraText.of("gui.nonhost_wardrobe.note"), middle, (HEADER + entityY) / 2, modelBgSize, true, TextUtils.Alignment.CENTER);
        note.centerVertically = true;
        addRenderableWidget(note);
        pinState = new Label(Component.empty(), middle, (entityBottom + buttonY) / 2, modelBgSize, true, TextUtils.Alignment.CENTER);
        pinState.centerVertically = true;
        addRenderableWidget(pinState);

        addRenderableWidget(new Button(entityX, buttonY, modelBgSize, 20,
                FiguraText.of("gui.nonhost_wardrobe.reload"), FiguraText.of("gui.nonhost_wardrobe.reload.tooltip"), bx -> reloadFromServer()));

        // -- right -- //

        info = new AvatarInfoWidget(width - panels - 4, 28, panels, buttonY - 32, targetId);
        UIHelper.addRenderableOnly(this, info);
        info.tick();

        int doneWidth = Math.min(panels, 134);
        addRenderableWidget(new Button(width - doneWidth - 4, buttonY, doneWidth, 20, FiguraText.of("gui.done"), null, bx -> onClose()));

        updatePinState();
        updateArrows();
    }

    // 위쪽 띠 — 내 옷장의 탭 막대와 같은 바탕 · 탭 자리는 비운다(탭 그림에 띠가 들어 있다)
    @Override
    public void renderBackground(GuiGraphicsExtractor gui, float delta) {
        super.renderBackground(gui, delta);
        int tabX = width / 2 - TAB_WIDTH / 2, tabEnd = tabX + TAB_WIDTH;
        UIHelper.blitSliced(gui, 0, 0, tabX, HEADER, 0f, 0f, 15, 15, 15, 15, PanelSelectorWidget.BACKGROUND);
        UIHelper.blitSliced(gui, tabEnd, 0, width - tabEnd, HEADER, 0f, 0f, 15, 15, 15, 15, PanelSelectorWidget.BACKGROUND);
    }

    @Override
    public void tick() {
        super.tick();

        // 대상이 되살아나거나 다시 들어오면 엔티티가 새것이다
        Player current = minecraft.level == null ? null : minecraft.level.getPlayerByUUID(targetId);
        if (current != null && current != target)
            setTarget(current);

        updatePinState();
        updateArrows();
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
