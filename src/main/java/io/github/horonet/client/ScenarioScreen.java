package io.github.horonet.client;

import io.github.horonet.network.ScenarioData;
import io.github.horonet.network.ScenarioPayloads;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Scenario Controller: a list of rules on the left, the selected rule on the right as two halves,
 * WHEN (trigger + its settings) and DO (action + its settings). Items are taken from the main hand.
 */
public class ScenarioScreen extends Screen {
    private static final int W = 340;
    private static final int H = 222;
    private static final int LIST_W = 104;
    private static final int TEXT = 0xFF404040;
    private static final int GREY = 0xFF707070;
    private static final int OK = 0xFF2E7D32;
    private static final int BAD = 0xFF8B3030;

    private ScenarioPayloads.Sync data;
    private int selected;
    /** The selected rule as it is being edited (saved with the Save / Run buttons). */
    private ScenarioData edit;
    private int left;
    private int top;
    private final long openedAt = System.currentTimeMillis();

    private EditBox nameBox;
    private EditBox secondsBox;
    private EditBox deviceBox;
    private EditBox countBox;
    private EditBox fromBox;
    private EditBox toBox;
    private EditBox moveCountBox;
    private EditBox textBox;

    public ScenarioScreen(ScenarioPayloads.Sync data) {
        super(Component.translatable("block.horonet.scenario_controller"));
        this.data = data;
        select(0);
    }

    BlockPos pos() {
        return data.pos();
    }

    void update(ScenarioPayloads.Sync fresh) {
        this.data = fresh;
        select(Math.min(selected, Math.max(0, fresh.scenarios().size() - 1)));
        if (minecraft != null) {
            rebuild();
        }
    }

    private void select(int i) {
        List<ScenarioData> list = data.scenarios();
        selected = Math.max(0, i);
        edit = selected < list.size() ? list.get(selected).copy() : null;
    }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(2, (height - H) / 2);
        rebuild();
    }

    // ------------------------------------------------------------------ widgets

    private int ex() {
        return left + LIST_W + 14;
    }

    private EditBox number(int x, int y, int w, int value, int max) {
        EditBox b = new EditBox(font, x, y, w, 16, Component.empty());
        b.setMaxLength(max);
        b.setFilter(s -> s.matches("[0-9]*"));
        b.setValue(value > 0 ? String.valueOf(value) : "");
        b.setEditable(data.owner());
        return addRenderableWidget(b);
    }

    private Button button(Component text, int x, int y, int w, Button.OnPress press) {
        Button b = addRenderableWidget(Button.builder(text, press).bounds(x, y, w, 16).build());
        b.active = data.owner();
        return b;
    }

    private void rebuild() {
        clearWidgets();
        setFocused(null);
        nameBox = secondsBox = deviceBox = countBox = fromBox = toBox = moveCountBox = textBox = null;
        addRenderableWidget(Button.builder(Component.literal("?"),
                        b -> io.github.horonet.client.manual.ManualOpener.open("scenarios"))
                .bounds(left + W - 22, top + 3, 16, 14).build());
        if (data.scenarios().size() < ScenarioPayloads.MAX) {
            button(Component.translatable("horonet.scenario.add"), left + 8, top + H - 24, LIST_W, b -> {
                selected = data.scenarios().size();
                send(ScenarioPayloads.Edit.ADD);
            });
        }
        if (edit == null) {
            return;
        }
        int x = ex();
        int r = left + W - 8;
        nameBox = new EditBox(font, x, top + 34, 120, 16, Component.empty());
        nameBox.setMaxLength(24);
        nameBox.setValue(edit.name);
        nameBox.setHint(Component.translatable("horonet.scenario.name_hint").withStyle(ChatFormatting.DARK_GRAY));
        nameBox.setEditable(data.owner());
        addRenderableWidget(nameBox);
        button(Component.translatable(edit.enabled ? "horonet.service.on" : "horonet.service.off"), r - 84, top + 34, 84, b -> {
            pull();
            edit.enabled = !edit.enabled;
            rebuild();
        });
        // WHEN
        button(Component.translatable("horonet.scenario.trigger." + edit.trigger), x + 40, top + 58, r - x - 40, b -> {
            pull();
            edit.trigger = (edit.trigger + (hasShiftDown() ? ScenarioData.TRIGGERS - 1 : 1)) % ScenarioData.TRIGGERS;
            rebuild();
        });
        switch (edit.trigger) {
            case ScenarioData.T_INTERVAL -> secondsBox = number(x + 70, top + 80, 40, edit.tSeconds, 4);
            case ScenarioData.T_BELOW, ScenarioData.T_ABOVE -> {
                deviceBox = number(x + 40 + font.width(data.subnet() + "."), top + 80, 30, edit.tDevice, 3);
                countBox = number(r - 50, top + 80, 50, edit.tCount, 6);
                hand(x + 22, top + 100, ScenarioPayloads.Edit.HAND_TRIGGER);
            }
            default -> { }
        }
        // DO
        button(Component.translatable("horonet.scenario.action." + edit.action), x + 40, top + 124, r - x - 40, b -> {
            pull();
            edit.action = (edit.action + (hasShiftDown() ? ScenarioData.ACTIONS - 1 : 1)) % ScenarioData.ACTIONS;
            rebuild();
        });
        switch (edit.action) {
            case ScenarioData.A_MOVE -> {
                fromBox = number(x + 40, top + 146, 30, edit.aFrom, 3);
                toBox = number(x + 96, top + 146, 30, edit.aTo, 3);
                moveCountBox = number(r - 50, top + 166, 50, edit.aCount, 6);
                hand(x + 22, top + 166, ScenarioPayloads.Edit.HAND_ACTION);
            }
            case ScenarioData.A_MESSAGE -> {
                textBox = new EditBox(font, x, top + 146, r - x, 16, Component.empty());
                textBox.setMaxLength(64);
                textBox.setValue(edit.aText);
                textBox.setHint(Component.translatable("horonet.scenario.text_hint").withStyle(ChatFormatting.DARK_GRAY));
                textBox.setEditable(data.owner());
                addRenderableWidget(textBox);
            }
            default -> { }
        }
        // bottom row
        int bw = (r - x - 8) / 3;
        button(Component.translatable("horonet.router.save"), x, top + H - 24, bw, b -> send(ScenarioPayloads.Edit.SAVE));
        button(Component.translatable("horonet.scenario.run"), x + bw + 4, top + H - 24, bw, b -> send(ScenarioPayloads.Edit.RUN));
        button(Component.translatable("horonet.scenario.delete"), x + 2 * (bw + 4), top + H - 24, bw,
                b -> send(ScenarioPayloads.Edit.DELETE));
    }

    /** The "take from hand" button next to an item slot. */
    private void hand(int x, int y, int op) {
        Button b = button(Component.literal("✋"), x, y, 18, btn -> send(op));
        b.setTooltip(Tooltip.create(Component.translatable("horonet.scenario.hand")));
    }

    /** Copies what is typed into the edited rule. */
    private void pull() {
        if (edit == null) {
            return;
        }
        if (nameBox != null) {
            edit.name = nameBox.getValue().strip();
        }
        if (secondsBox != null) {
            edit.tSeconds = parse(secondsBox, edit.tSeconds);
        }
        if (deviceBox != null) {
            edit.tDevice = parse(deviceBox, 0);
        }
        if (countBox != null) {
            edit.tCount = parse(countBox, 0);
        }
        if (fromBox != null) {
            edit.aFrom = parse(fromBox, 0);
            edit.aTo = parse(toBox, 0);
        }
        if (moveCountBox != null) {
            edit.aCount = parse(moveCountBox, edit.aCount);
        }
        if (textBox != null) {
            edit.aText = textBox.getValue();
        }
        edit.clean();
    }

    private static int parse(EditBox b, int fallback) {
        try {
            return b.getValue().isEmpty() ? fallback : Integer.parseInt(b.getValue());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private void send(int op) {
        pull();
        if (minecraft != null && minecraft.getConnection() != null) {
            ScenarioData d = edit != null ? edit : new ScenarioData();
            PacketDistributor.sendToServer(new ScenarioPayloads.Edit(data.pos(), op, edit != null ? selected : -1, d));
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
        }
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        super.renderBackground(g, mx, my, partial);
        g.pose().pushPose();
        g.pose().translate(left, top, 0f);
        PanelPainter.drawWindow(g, W, H);
        g.pose().popPose();
        // the list column
        g.fill(left + 6, top + 20, left + LIST_W + 8, top + H - 28, 0x18000000);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        float t = Math.min(1f, (System.currentTimeMillis() - openedAt) / 160f);
        float s = 0.95f + 0.05f * (1f - (1f - t) * (1f - t));
        g.pose().pushPose();
        g.pose().translate(width / 2f, height / 2f, 0);
        g.pose().scale(s, s, 1f);
        g.pose().translate(-width / 2f, -height / 2f, 0);
        super.render(g, mx, my, partial);
        g.drawString(font, title, left + 8, top + 6, TEXT, false);
        // network + output
        Component net = data.inNetwork() ? Component.translatable("horonet.scenario.network", data.ssid())
                : Component.translatable("horonet.scenario.no_network");
        int nx = left + W - 26 - font.width(net);
        g.drawString(font, net, Math.max(left + 8 + font.width(title) + 8, nx), top + 6, data.inNetwork() ? OK : BAD, false);
        drawList(g, mx, my);
        drawEditor(g);
        g.pose().popPose();
    }

    private void drawList(GuiGraphics g, int mx, int my) {
        List<ScenarioData> list = data.scenarios();
        int y = top + 24;
        for (int i = 0; i < list.size(); i++) {
            ScenarioData d = list.get(i);
            boolean sel = i == selected;
            boolean hover = mx >= left + 6 && mx < left + LIST_W + 8 && my >= y - 2 && my < y + 18;
            if (sel || hover) {
                g.fill(left + 6, y - 2, left + LIST_W + 8, y + 18, sel ? 0x3A3F6FB5 : 0x18000000);
            }
            g.fill(left + 10, y + 2, left + 14, y + 6, d.enabled ? 0xFF3FBF50 : 0xFF909090);
            String name = d.name.isEmpty() ? "#" + (i + 1) : d.name;
            g.drawString(font, font.plainSubstrByWidth(name, LIST_W - 12), left + 18, y, TEXT, false);
            g.drawString(font, font.plainSubstrByWidth(
                            Component.translatable("horonet.scenario.trigger." + d.trigger).getString(), LIST_W - 12),
                    left + 18, y + 9, GREY, false);
            y += 22;
        }
        if (list.isEmpty()) {
            int yy = top + 26;
            for (var line : font.split(Component.translatable("horonet.scenario.empty"), LIST_W - 4)) {
                g.drawString(font, line, left + 10, yy, GREY, false);
                yy += 10;
            }
        }
    }

    private void drawEditor(GuiGraphics g) {
        int x = ex();
        int r = left + W - 8;
        if (edit == null) {
            int y = top + 40;
            for (var line : font.split(Component.translatable("horonet.scenario.intro"), r - x)) {
                g.drawString(font, line, x, y, GREY, false);
                y += 10;
            }
            return;
        }
        g.drawString(font, Component.translatable("horonet.scenario.fired", edit.fired), x, top + 22, GREY, false);
        g.drawString(font, Component.translatable("horonet.scenario.when"), x, top + 62, 0xFF3F6FB5, false);
        String prefix = data.subnet() + ".";
        switch (edit.trigger) {
            case ScenarioData.T_INTERVAL -> {
                g.drawString(font, Component.translatable("horonet.scenario.every"), x, top + 84, GREY, false);
                g.drawString(font, Component.translatable("horonet.scenario.seconds"), x + 114, top + 84, GREY, false);
            }
            case ScenarioData.T_BELOW, ScenarioData.T_ABOVE -> {
                g.drawString(font, Component.translatable("horonet.scenario.device"), x, top + 84, GREY, false);
                g.drawString(font, prefix, x + 40, top + 84, TEXT, false);
                g.drawString(font, edit.trigger == ScenarioData.T_BELOW ? "<" : ">", r - 60, top + 84, TEXT, false);
                drawItem(g, x, top + 100, edit.tItem);
            }
            default -> hint(g, x, top + 82, r - x, "horonet.scenario.hint.t" + edit.trigger);
        }
        g.drawString(font, Component.translatable("horonet.scenario.do"), x, top + 128, 0xFFB07000, false);
        switch (edit.action) {
            case ScenarioData.A_MOVE -> {
                g.drawString(font, Component.translatable("horonet.scenario.from"), x, top + 150, GREY, false);
                g.drawString(font, "→", x + 80, top + 150, TEXT, false);
                g.drawString(font, "(" + prefix + "…)", x + 132, top + 150, GREY, false);
                g.drawString(font, Component.translatable("horonet.scenario.max"), r - 50 - 4 - font.width(
                        Component.translatable("horonet.scenario.max")), top + 170, GREY, false);
                drawItem(g, x, top + 166, edit.aItem);
            }
            case ScenarioData.A_MESSAGE -> { }
            default -> hint(g, x, top + 148, r - x, "horonet.scenario.hint.a" + edit.action);
        }
        if (!data.owner()) {
            g.drawString(font, Component.translatable("horonet.router.owner_only"), x, top + H - 36, BAD, false);
        }
    }

    private void hint(GuiGraphics g, int x, int y, int w, String key) {
        for (var line : font.split(Component.translatable(key), w)) {
            g.drawString(font, line, x, y, GREY, false);
            y += 10;
        }
    }

    /** An item slot with the chosen item (empty = any item). */
    private void drawItem(GuiGraphics g, int x, int y, String id) {
        g.fill(x, y, x + 18, y + 18, 0xFF8B8B8B);
        g.fill(x + 1, y + 1, x + 17, y + 17, 0xFF373737);
        ResourceLocation rl = id.isEmpty() ? null : ResourceLocation.tryParse(id);
        ItemStack st = rl == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(rl));
        if (!st.isEmpty()) {
            g.renderItem(st, x + 1, y + 1);
        }
        Component label = st.isEmpty() ? Component.translatable("horonet.scenario.item_any") : st.getHoverName();
        g.drawString(font, font.plainSubstrByWidth(label.getString(), 100), x + 44, y + 5, TEXT, false);
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && mx >= left + 6 && mx < left + LIST_W + 8) {
            int y = top + 24;
            for (int i = 0; i < data.scenarios().size(); i++) {
                if (my >= y - 2 && my < y + 18) {
                    if (i != selected) {
                        select(i);
                        rebuild();
                        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
                    }
                    return true;
                }
                y += 22;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        boolean typing = getFocused() instanceof EditBox;
        if (!typing && minecraft != null && minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
