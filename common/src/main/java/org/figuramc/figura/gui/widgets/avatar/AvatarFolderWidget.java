package org.figuramc.figura.gui.widgets.avatar;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.figuramc.figura.avatar.local.LocalAvatarFetcher;
import org.figuramc.figura.gui.widgets.ContainerButton;
import org.figuramc.figura.gui.widgets.lists.AvatarList;
import org.figuramc.figura.utils.ui.UIHelper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;

public class AvatarFolderWidget extends AbstractAvatarWidget {

    private static final int TREE_COLOR = 0xFF645561;

    private final HashMap<String, AbstractAvatarWidget> entries = new HashMap<>();
    private final ArrayList<AbstractAvatarWidget> sortedEntries = new ArrayList<>();

    public AvatarFolderWidget(int depth, int width, LocalAvatarFetcher.FolderPath avatar, AvatarList parent) {
        super(depth, width, 20, avatar, parent);

        AvatarFolderWidget instance = this;
        this.button = new ContainerButton(parent, getX() + indent(depth, width), getY(), width - indent(depth, width), 20, getName(), null, button -> {
            toggleEntries(showChildren());
            parent.updateScroll();
        }) {
            @Override
            protected void renderText(GuiGraphicsExtractor gui, float delta) {
                super.renderText(gui, delta);

                // fix tooltip
                if (tooltip() == getMessage())
                    setTooltip(instance.getName());
            }

            // 닫힌 폴더도 흰 글씨 — 어두운 회색은 버튼 바탕에 묻힌다(닫힘은 폴더 그림이 말한다)
            @Override
            protected int getTextColor() {
                return 0xFFFFFF;
            }

            @Override
            public void setHovered(boolean hovered) {
                if (!hovered && UIHelper.getContext() == context && context.isVisible())
                    hovered = true;

                super.setHovered(hovered);
            }
        };

        children.add(this.button);

        update(avatar, "");

        boolean expanded = avatar.isExpanded();
        ((ContainerButton) this.button).setToggled(expanded);
        this.button.shouldHaveBackground(false);

        toggleEntries(expanded);
        parent.updateScroll();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui) {
        int mouseX = gui.mouseX();
        int mouseY = gui.mouseY();
        float delta = gui.partialTicks();
        if (!isVisible() || !this.button.isVisible())
            return;

        if (showChildren()) {
            int y0 = parent.getY() + parent.scissorsY;
            int y1 = y0 + parent.getHeight() + parent.scissorsHeight;

            for (AbstractAvatarWidget value : entries.values())
                value.button.setVisible(value.getY() < y1 && value.getY() + value.getHeight() > y0);

            renderTree(gui);
            super.extractRenderState(gui);

            for (AbstractAvatarWidget value : entries.values())
                value.button.setVisible(true);
        } else {
            super.extractRenderState(gui);
        }
    }

    // 연 폴더에서 바로 아래 줄들로 내려가는 가지
    private void renderTree(GuiGraphicsExtractor gui) {
        int childX = getX() + indent(depth + 1, getWidth());
        int lineX = getX() + indent() + 4;
        if (childX <= lineX)
            return;

        int lineY = getY() + 20;
        for (AbstractAvatarWidget entry : sortedEntries) {
            if (!entry.isVisible())
                continue;
            int middle = entry.getY() + (entry instanceof AvatarFolderWidget ? 10 : 12);
            gui.fill(lineX, lineY, lineX + 1, middle + 1, TREE_COLOR);
            gui.fill(lineX + 1, middle, childX, middle + 1, TREE_COLOR);
            lineY = middle + 1;
        }
    }

    @Override
    public void update(LocalAvatarFetcher.AvatarPath path, String filter) {
        super.update(path, filter);

        if (!(path instanceof LocalAvatarFetcher.FolderPath folderPath))
            return;

        for (AbstractAvatarWidget value : entries.values())
            value.filter = this.filter;

        // update children
        HashSet<String> missingPaths = new HashSet<>(entries.keySet());
        for (LocalAvatarFetcher.AvatarPath child : folderPath.getChildren()) {
            String str = child.getPath() + child.getName();

            // skip unfiltered
            if (!child.search(filter))
                continue;

            // update children
            AbstractAvatarWidget childEntry = entries.get(str);
            if (childEntry != null)
                childEntry.update(child, filter);

            // remove from exclusion list
            missingPaths.remove(str);

            // add children
            this.entries.computeIfAbsent(str, s -> {
                AbstractAvatarWidget entry = child instanceof LocalAvatarFetcher.FolderPath folder ? new AvatarFolderWidget(depth + 1, getWidth(), folder, parent) : new AvatarWidget(depth + 1, getWidth(), child, parent);
                children.add(entry);
                entry.setVisible(showChildren());
                return entry;
            });
        }

        // remove missing avatars
        for (String str : missingPaths)
            children.remove(entries.remove(str));

        sortedEntries.clear();
        sortedEntries.addAll(entries.values());

        // sort children
        children.sort((children1, children2) -> {
            if (children1 instanceof AbstractAvatarWidget avatar1 && children2 instanceof AbstractAvatarWidget avatar2)
                return avatar1.compareTo(avatar2);
            return 0;
        });
        sortedEntries.sort(AbstractAvatarWidget::compareTo);

        // update height
        updateHeight();
    }

    public void toggleEntries(boolean toggle) {
        toggle = toggle && showChildren();
        avatar.setExpanded(toggle);

        for (AbstractAvatarWidget widget : entries.values()) {
            widget.setVisible(toggle);

            if (widget instanceof AvatarFolderWidget folder)
                folder.toggleEntries(toggle);
        }

        updateHeight();
    }

    private void updateHeight() {
        int height = 20;

        boolean show = showChildren();
        for (AbstractAvatarWidget entry : entries.values()) {
            if (entry instanceof AvatarFolderWidget folder)
                folder.updateHeight();
            if (show) height += entry.getHeight() + 2;
        }

        this.setHeight(height);
    }

    @Override
    public void setX(int x) {
        super.setX(x);
        for (AbstractAvatarWidget widget : sortedEntries) {
            if (widget.isVisible())
                widget.setX(x);
        }
    }

    @Override
    public void setY(int y) {
        super.setY(y);

        y = 22;
        for (AbstractAvatarWidget widget : sortedEntries) {
            if (widget.isVisible()) {
                widget.setY(this.getY() + y);
                y += widget.getHeight() + 2;
            }
        }
    }

    @Override
    public boolean filtered() {
        boolean result = super.filtered();

        for (AbstractAvatarWidget value : entries.values()) {
            if (result) break;
            result = value.filtered();
        }

        return result;
    }

    public boolean showChildren() {
        return ((ContainerButton) this.button).isToggled();
    }
}
