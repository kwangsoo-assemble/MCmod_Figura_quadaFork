package org.figuramc.figura.gui.widgets.lists;

import com.mojang.blaze3d.Blaze3D;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.util.Mth;
import org.figuramc.figura.avatar.AvatarManager;
import org.figuramc.figura.avatar.local.LocalAvatarFetcher;
import org.figuramc.figura.gui.screens.AbstractPanelScreen;
import org.figuramc.figura.gui.widgets.Button;
import org.figuramc.figura.gui.widgets.SearchBar;
import org.figuramc.figura.gui.widgets.avatar.AbstractAvatarWidget;
import org.figuramc.figura.gui.widgets.avatar.AvatarFolderWidget;
import org.figuramc.figura.gui.widgets.avatar.AvatarWidget;
import org.figuramc.figura.utils.FiguraIdentifier;
import org.figuramc.figura.utils.FiguraText;
import org.figuramc.figura.utils.ui.UIHelper;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

public class AvatarList extends AbstractList {

    // -- Variables -- // 
    private final HashMap<Path, AbstractAvatarWidget> avatars = new HashMap<>();
    private final ArrayList<AbstractAvatarWidget> avatarList = new ArrayList<>();

    // 목록이 놓이는 자리 — 위는 검색칸 아래 · 아래는 창틀을 덮지 않게 띄운다
    private static final int TOP = 28, BOTTOM = 5;

    private int totalHeight = 0;
    private String filter = "";

    public static Path selectedEntry;

    /**
     * 줄을 누르면 할 일 · 지금 고른 것 (2026-10-23 M42). 옷장은 {@link #HOST}(나 자신 — 예전 그대로),
     * 남 세팅용 옷장은 대상 플레이어에게 입히고 고정하는 것을 넘긴다
     */
    public interface Picker {
        boolean isSelected(LocalAvatarFetcher.AvatarPath avatar);
        void pick(LocalAvatarFetcher.AvatarPath avatar);
    }

    public static final Picker HOST = new Picker() {
        @Override
        public boolean isSelected(LocalAvatarFetcher.AvatarPath avatar) {
            return avatar.getTheActualPathForThis().equals(selectedEntry);
        }

        @Override
        public void pick(LocalAvatarFetcher.AvatarPath avatar) {
            AvatarManager.loadLocalAvatar(avatar.getPath());
            selectedEntry = avatar.getTheActualPathForThis();
        }

    };

    /** 내 아바타 선택 해제 */
    public static void unselect() {
        AvatarManager.loadLocalAvatar(null);
        selectedEntry = null;
    }

    public final Picker picker;

    // -- Constructors -- //

    public AvatarList(int x, int y, int width, int height, AbstractPanelScreen parentScreen) {
        this(x, y, width, height, parentScreen, HOST);
    }

    public AvatarList(int x, int y, int width, int height, AbstractPanelScreen parentScreen, Picker picker) {
        super(x, y, width, height);
        this.picker = picker;

        // 검색칸 · 루트 폴더 열기 — 폴더 그림은 20 칸 안의 3 ~ 17 이라, 보이는 오른쪽 끝을 목록 끝(안쪽 4)에 맞춘다
        children.add(new SearchBar(x + 4, y + 4, width - 26, 20, s -> {
            if (!filter.equals(s))
                scrollBar.setScrollProgress(0f);
            filter = s;
        }));
        children.add(new Button(
                x + width - 21, y + 4,
                20, 20, 0, 0, 20,
                FiguraIdentifier.of("textures/gui/folder.png"),
                60, 20,
                FiguraText.of("gui.wardrobe.folder.tooltip"),
                button -> Blaze3D.openUri(LocalAvatarFetcher.getLocalAvatarDirectory().toUri()))
        );

        // scrollbar
        this.scrollBar.setY(y + TOP);
        this.scrollBar.setHeight(height - TOP - BOTTOM);

        // scissors
        this.updateScissors(1, TOP - 1, -2, 1 - TOP - BOTTOM);

        // initial load
        loadContents();
        scrollToSelected();
    }

    // -- Functions -- // 
    @Override
    public void tick() {
        // update list
        loadContents();
        super.tick();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui) {
        int mouseX = gui.mouseX();
        int mouseY = gui.mouseY();
        float delta = gui.partialTicks();
        int x = getX();
        int y = getY();
        int width = getWidth();
        int height = getHeight();

        // background and scissors
        UIHelper.blitSliced(gui, x, y, width, height, UIHelper.OUTLINE_FILL);
        enableScissors(gui);

        // scrollbar
        totalHeight = -2;
        for (AbstractAvatarWidget avatar : avatarList)
            totalHeight += avatar.getHeight() + 2;
        int view = height - TOP - BOTTOM;
        int entryHeight = avatarList.isEmpty() ? 0 : totalHeight / avatarList.size();

        scrollBar.setVisible(totalHeight > view);
        scrollBar.setScrollRatio(entryHeight, totalHeight - view);

        // render list
        // 좌우 끝을 검색칸(안쪽 4)과 맞춘다 — 스크롤 막대가 있으면 막대가 오른쪽 끝에 온다
        int entryWidth = width - (scrollBar.isVisible() ? 22 : 8);
        int yOffset = TOP - (scrollBar.isVisible() ? (int) Mth.lerp(scrollBar.getScrollProgress(), 0, totalHeight - view) : 0);
        boolean hidden = false;

        for (AbstractAvatarWidget avatar : avatarList) {
            if (hidden) continue;

            avatar.setWidth(entryWidth);
            avatar.setX(x + 4);
            avatar.setY(y + yOffset);

            if (avatar.getY() + avatar.getHeight() > y + scissorsY)
                avatar.extractRenderState(gui);

            yOffset += avatar.getHeight() + 2;
            if (yOffset > height)
                hidden = true;
        }

        // reset scissor
        gui.disableScissor();

        // render children
        super.extractRenderState(gui);

        // loading badge
        if (!LocalAvatarFetcher.isLoaded())
            UIHelper.renderLoading(gui, x + width / 2, y + height / 2);
    }

    private void loadContents() {
        LocalAvatarFetcher.reloadAvatars();

        // Load avatars // 
        HashSet<Path> missingPaths = new HashSet<>(avatars.keySet());
        for (LocalAvatarFetcher.AvatarPath avatar : List.copyOf(LocalAvatarFetcher.ALL_AVATARS)) {
            Path path = avatar.getTheActualPathForThis();

            // filter
            if (!avatar.search(filter))
                continue;

            // update current
            AbstractAvatarWidget widget = avatars.get(path);
            if (widget != null)
                widget.update(avatar, filter);

            // do not remove if passed
            missingPaths.remove(path);

            // add to the avatar list
            avatars.computeIfAbsent(path, p -> {
                int width = this.getWidth() - 22;
                AbstractAvatarWidget entry = avatar instanceof LocalAvatarFetcher.FolderPath folder ? new AvatarFolderWidget(0, width, folder, this) : new AvatarWidget(0, width, avatar, this);

                avatarList.add(entry);
                children.add(entry);

                return entry;
            });
        }

        // remove missing avatars
        for (Path missingPath : missingPaths) {
            AbstractAvatarWidget obj = avatars.remove(missingPath);
            avatarList.remove(obj);
            children.remove(obj);
        }

        // sort lists
        avatarList.sort(AbstractAvatarWidget::compareTo);
        children.sort((children1, children2) -> {
            if (children1 instanceof AbstractAvatarWidget avatar1 && children2 instanceof AbstractAvatarWidget avatar2)
                return avatar1.compareTo(avatar2);
            return 0;
        });
    }

    public void updateScroll() {
        // store old scroll pos
        int view = getHeight() - TOP - BOTTOM;
        double pastScroll = (totalHeight - view) * scrollBar.getScrollProgress();

        // get new height
        totalHeight = -2;
        for (AbstractAvatarWidget avatar : avatarList)
            totalHeight += avatar.getHeight() + 2;

        // set new scroll percentage
        scrollBar.setScrollProgress(totalHeight > view ? pastScroll / (totalHeight - view) : 0);
    }

    public void scrollToSelected() {
        double y = 0;

        // get height
        totalHeight = 0;
        for (AbstractAvatarWidget avatar : avatarList) {
            if (avatar.isSelectedEntry())
                y = totalHeight;
            else
                totalHeight += avatar.getHeight() + 2;
        }

        // set scroll
        scrollBar.setScrollProgressNoAnim(y / totalHeight);
    }

    @Override
    public List<? extends GuiEventListener> contents() {
        return avatarList;
    }
}
