package net.blay09.mods.waystones.compat.shogi;

import com.mojang.blaze3d.platform.InputConstants;
import net.blay09.mods.balm.Balm;
import net.blay09.mods.waystones.client.config.WarpRequirementRuleEditScreen;
import net.blay09.mods.waystones.client.gui.widget.AbstractWaystoneList;
import net.blay09.mods.waystones.client.gui.widget.ShogiRuleList;
import net.blay09.mods.waystones.network.message.ServerboundUpdateWarpRequirementsPacket;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class ShogiRuleEditorScreen extends Screen {
    private static final int WIDTH = 270;
    private static final int HEADER_HEIGHT = 64;
    private static final int FOOTER_HEIGHT = 33;
    private final List<Rule> rules = new ArrayList<>();
    private String searchText = "";
    private double scrollAmount;
    private @Nullable ShogiRuleList ruleList;

    public ShogiRuleEditorScreen(List<String> requirements) {
        super(Component.translatable("gui.waystones.shogi_rules.title"));
        requirements.forEach(expression -> rules.add(new Rule(expression)));
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }

    @Override
    protected void init() {
        final int baseHeight = 200;
        final int baseRows = (baseHeight - HEADER_HEIGHT - FOOTER_HEIGHT) / AbstractWaystoneList.ENTRY_HEIGHT;
        final int layoutHeight = Math.min(Math.max(baseHeight, height - 40),
                baseHeight + 4 + Math.max(0, rules.size() - baseRows) * AbstractWaystoneList.ENTRY_HEIGHT);
        final int left = (width - WIDTH) / 2;
        final int top = (height - layoutHeight) / 2;
        final int rowLeft = (width - AbstractWaystoneList.ENTRY_WIDTH) / 2;
        final int titleWidth = font.width(title);
        addRenderableWidget(new StringWidget((width - titleWidth) / 2, top + 20, titleWidth, font.lineHeight, title, font));

        ruleList = addRenderableWidget(new ShogiRuleList(left, top + HEADER_HEIGHT, WIDTH,
                layoutHeight - HEADER_HEIGHT - FOOTER_HEIGHT, this));
        final var searchBox = new EditBox(font, rowLeft, top + HEADER_HEIGHT - 24,
                AbstractWaystoneList.ENTRY_WIDTH - 22, 20,
                Component.translatable("gui.waystones.shogi_rules.search"));
        searchBox.setHint(Component.translatable("gui.waystones.shogi_rules.search"));
        searchBox.setValue(searchText);
        searchBox.setResponder(text -> {
            searchText = text;
            scrollAmount = 0;
            updateList();
        });
        addRenderableWidget(searchBox);
        final var addLabel = Component.translatable("gui.waystones.shogi_rules.add");
        final var addButton = Button.builder(Component.literal("+"), _ -> editRule(null))
                .bounds(searchBox.getRight() + 2, searchBox.getY(), 20, 20).build();
        addButton.setTooltip(Tooltip.create(addLabel));
        addRenderableWidget(addButton);
        final int footerY = top + layoutHeight - FOOTER_HEIGHT + 5;
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, _ -> saveAndClose())
                .bounds(rowLeft, footerY, 108, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, _ -> onClose())
                .bounds(rowLeft + 112, footerY, 108, 20).build());
        updateList();
    }

    private void updateList() {
        if (ruleList != null) {
            final var query = searchText.toLowerCase(Locale.ROOT);
            ruleList.setRules(rules.stream().filter(rule -> rule.expression.toLowerCase(Locale.ROOT).contains(query)).toList());
            ruleList.setScrollAmount(scrollAmount);
        }
    }

    @Override
    public void removed() {
        if (ruleList != null) {
            scrollAmount = ruleList.scrollAmount();
        }
        super.removed();
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return getFocused() != null && isDragging() && event.button() == InputConstants.MOUSE_BUTTON_LEFT
                && getFocused().mouseDragged(event, dragX, dragY);
    }

    public void editRule(@Nullable Rule rule) {
        minecraft.gui.setScreen(new WarpRequirementRuleEditScreen(this, rule != null ? rule.expression : searchText, value -> {
            if (rule == null) {
                rules.add(new Rule(value));
            } else {
                rule.expression = value;
            }
        }));
    }

    public void deleteRule(Rule rule) {
        if (ruleList != null) {
            scrollAmount = ruleList.scrollAmount();
        }
        rules.remove(rule);
        updateList();
    }

    public void reorderRule(Rule rule, Rule other) {
        final int index = rules.indexOf(rule);
        final int otherIndex = rules.indexOf(other);
        if (index >= 0 && otherIndex >= 0) {
            Collections.swap(rules, index, otherIndex);
        }
    }

    public void moveRuleToTop(Rule rule) {
        if (rules.remove(rule)) {
            rules.addFirst(rule);
        }
    }

    public void moveRuleToBottom(Rule rule) {
        if (rules.remove(rule)) {
            rules.add(rule);
        }
    }

    private void saveAndClose() {
        Balm.networking().sendToServer(new ServerboundUpdateWarpRequirementsPacket(rules.stream().map(rule -> rule.expression).toList()));
        onClose();
    }

    /**
     * Only purpose of this class is to have a stable identity object for a rule.
     */
    public static class Rule {
        public String expression;

        private Rule(String expression) {
            this.expression = expression;
        }
    }
}
