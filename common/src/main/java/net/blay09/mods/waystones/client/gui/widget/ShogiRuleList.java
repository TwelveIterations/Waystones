package net.blay09.mods.waystones.client.gui.widget;

import net.blay09.mods.waystones.compat.shogi.ShogiRuleEditorScreen.Rule;
import net.blay09.mods.waystones.compat.shogi.ShogiRuleEditorScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

public class ShogiRuleList extends ContainerObjectSelectionList<ShogiRuleList.RuleEntry> implements ListDragController {

    private static final int MARGIN = 2;
    private static final int DRAG_HANDLE_WIDTH = 16;
    private static final int EDIT_BUTTON_WIDTH = 18;
    private static final int REMOVE_BUTTON_WIDTH = 18;
    private static final int BUTTON_LEFT_OFFSET = DRAG_HANDLE_WIDTH + MARGIN;
    private static final int BUTTON_RIGHT_OFFSET = EDIT_BUTTON_WIDTH + MARGIN + REMOVE_BUTTON_WIDTH + MARGIN;
    private static final int BUTTON_WIDTH = AbstractWaystoneList.ENTRY_WIDTH - BUTTON_LEFT_OFFSET - BUTTON_RIGHT_OFFSET;

    private final ShogiRuleEditorScreen screen;
    private final List<RuleEntry> entries = new ArrayList<>();
    private @Nullable RuleEntry draggedEntry;
    private double dragMouseY;
    private double dragGrabOffsetY;
    private boolean extractingDraggedEntry;

    public ShogiRuleList(int x, int y, int width, int height, ShogiRuleEditorScreen screen) {
        super(Minecraft.getInstance(), width, height, y, AbstractWaystoneList.ENTRY_HEIGHT);
        this.screen = screen;
        setX(x);
    }

    public void setRules(List<Rule> rules) {
        entries.clear();
        for (Rule rule : rules) {
            entries.add(new RuleEntry(rule));
        }
        replaceEntries(entries);
        refreshScrollAmount();
    }

    @Override
    public void startDragging(Object entry, double mouseY) {
        if (!(entry instanceof RuleEntry ruleEntry)) {
            return;
        }
        draggedEntry = ruleEntry;
        dragMouseY = mouseY;
        dragGrabOffsetY = mouseY - ruleEntry.getY();
    }

    @Override
    public void dragTo(double mouseY) {
        if (draggedEntry == null) {
            return;
        }

        dragMouseY = mouseY;

        final int edgeScrollArea = 12;
        if (mouseY < getY() + edgeScrollArea) {
            setScrollAmount(scrollAmount() - 4);
        } else if (mouseY > getBottom() - edgeScrollArea) {
            setScrollAmount(scrollAmount() + 4);
        }

        final var targetEntry = getEntryAtPosition(getRowLeft(), mouseY);
        if (targetEntry == null || targetEntry == draggedEntry) {
            return;
        }

        int draggedIndex = entries.indexOf(draggedEntry);
        final int targetIndex = entries.indexOf(targetEntry);
        if (draggedIndex == -1 || targetIndex == -1) {
            return;
        }

        final int direction = Integer.compare(targetIndex, draggedIndex);
        while (draggedIndex != targetIndex) {
            final int nextIndex = draggedIndex + direction;
            final var nextEntry = entries.get(nextIndex);
            screen.reorderRule(draggedEntry.rule, nextEntry.rule);
            Collections.swap(entries, draggedIndex, nextIndex);
            replaceEntries(entries);
            draggedIndex = nextIndex;
        }
    }

    @Override
    public void stopDragging() {
        draggedEntry = null;
    }

    @Override
    public void moveUp(Object entry) {
        moveBy(entry, -1);
    }

    @Override
    public void moveDown(Object entry) {
        moveBy(entry, 1);
    }

    private void moveBy(Object entry, int offset) {
        if (!(entry instanceof RuleEntry listEntry)) {
            return;
        }
        final int currentIndex = entries.indexOf(listEntry);
        final int targetIndex = currentIndex + offset;
        if (currentIndex == -1 || targetIndex < 0 || targetIndex >= entries.size()) {
            return;
        }

        final var targetEntry = entries.get(targetIndex);
        screen.reorderRule(listEntry.rule, targetEntry.rule);
        Collections.swap(entries, currentIndex, targetIndex);
        replaceEntries(entries);
    }

    @Override
    public void moveToTop(Object entry) {
        if (!(entry instanceof RuleEntry ruleEntry)) {
            return;
        }
        final int currentIndex = entries.indexOf(ruleEntry);
        final int targetIndex = 0;
        if (currentIndex == -1 || currentIndex == targetIndex) {
            return;
        }

        screen.moveRuleToTop(ruleEntry.rule);

        int index = currentIndex;
        while (index != targetIndex) {
            Collections.swap(entries, index, index - 1);
            index--;
        }
        replaceEntries(entries);
    }

    @Override
    public void moveToBottom(Object entry) {
        if (!(entry instanceof RuleEntry ruleEntry)) {
            return;
        }
        final int currentIndex = entries.indexOf(ruleEntry);
        final int targetIndex = entries.size() - 1;
        if (currentIndex == -1 || currentIndex == targetIndex) {
            return;
        }

        screen.moveRuleToBottom(ruleEntry.rule);

        int index = currentIndex;
        while (index != targetIndex) {
            Collections.swap(entries, index, index + 1);
            index++;
        }
        replaceEntries(entries);
    }

    @Override
    public boolean isDragging(Object entry) {
        return draggedEntry == entry;
    }

    @Override
    public int getRowWidth() {
        return AbstractWaystoneList.ENTRY_WIDTH;
    }

    @Override
    protected void extractListBackground(GuiGraphicsExtractor graphics) {
    }

    @Override
    protected void extractListSeparators(GuiGraphicsExtractor graphics) {
    }

    @Override
    protected void extractListItems(GuiGraphicsExtractor graphics) {
        extractingDraggedEntry = false;
        super.extractListItems(graphics);

        if (draggedEntry != null) {
            extractingDraggedEntry = true;
            extractItem(graphics, draggedEntry);
            extractingDraggedEntry = false;
        }
    }

    public class RuleEntry extends ContainerObjectSelectionList.Entry<RuleEntry> {

        private final Rule rule;
        private final DragHandleButton dragHandleButton;
        private final Button ruleButton;
        private final EditWaystoneButton editButton;
        private final AbstractWidget actionButton;
        private final List<AbstractWidget> widgets;

        public RuleEntry(Rule rule) {
            this.rule = rule;
            ruleButton = Button.builder(Component.literal(rule.expression), _ -> screen.editRule(rule))
                    .bounds(0, 0, BUTTON_WIDTH, 20).build();
            ruleButton.setTooltip(Tooltip.create(Component.literal(rule.expression)));
            widgets = new ArrayList<>();
            dragHandleButton = new DragHandleButton(ShogiRuleList.this, this);
            widgets.add(dragHandleButton);
            widgets.add(ruleButton);

            editButton = new EditWaystoneButton(0,
                    0,
                    ShogiRuleList.this.getY(),
                    ShogiRuleList.this.getHeight(),
                    Component.translatable("gui.waystones.shogi_rule_editor.title"),
                    _ -> screen.editRule(rule));

            widgets.add(editButton);
            actionButton = new RemoveWaystoneGroupButton(0,
                    0,
                    ShogiRuleList.this.getY(),
                    ShogiRuleList.this.getHeight(),
                    _ -> screen.deleteRule(rule));
            widgets.add(actionButton);
        }

        @Override
        public void setX(int x) {
            super.setX(x);
            updateWidgetPositions();
        }

        @Override
        public void setY(int y) {
            super.setY(y);
            updateWidgetPositions();
        }

        private void updateWidgetPositions() {
            final int x = getX();
            final int y = getY() + 1;
            dragHandleButton.setPosition(x, y);
            ruleButton.setPosition(x + BUTTON_LEFT_OFFSET, y);
            editButton.setPosition(x + BUTTON_LEFT_OFFSET + BUTTON_WIDTH + MARGIN, y + 4);
            actionButton.setPosition(x + BUTTON_LEFT_OFFSET + BUTTON_WIDTH + MARGIN + EDIT_BUTTON_WIDTH + MARGIN, y + 4);
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return widgets;
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return widgets;
        }

        @Override
        public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
            if (ShogiRuleList.this.isDragging(this)) {
                if (!extractingDraggedEntry) {
                    return;
                }

                final var pose = graphics.pose();
                pose.pushMatrix();
                pose.translate(0, (float) (dragMouseY - dragGrabOffsetY - getY()));
                widgets.forEach(widget -> widget.extractRenderState(graphics));
                pose.popMatrix();
                return;
            }

            widgets.forEach(widget -> widget.extractRenderState(graphics));
        }

        @Override
        public void visitWidgets(Consumer<AbstractWidget> consumer) {
            widgets.forEach(consumer);
        }
    }
}
