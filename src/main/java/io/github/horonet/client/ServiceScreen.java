package io.github.horonet.client;

import io.github.horonet.network.ServiceActionPayload;
import io.github.horonet.network.ServiceSyncPayload;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A DHCP or DNS server's settings, like a real one: its own address, and either the address pool it hands out
 * (DHCP) or its table of names (DNS). The top line says whether the router actually uses this server, and if not,
 * exactly what to type in the router.
 */
public class ServiceScreen extends Screen {
    private static final int W = 300;
    private static final int H = 214;
    private static final int TEXT = 0xFF404040;
    private static final int GREY = 0xFF707070;
    private static final int OK = 0xFF2E7D32;
    private static final int BAD = 0xFF8B3030;

    private ServiceSyncPayload data;
    private int left;
    private int top;
    private int height2;
    private int scroll;
    private long openedAt = System.currentTimeMillis();

    private EditBox ipBox;
    private EditBox fromBox;
    private EditBox toBox;
    private EditBox nameBox;
    private EditBox recIpBox;

    public ServiceScreen(ServiceSyncPayload data) {
        super(Component.translatable(data.kind() == 0 ? "block.horonet.dhcp_server" : "block.horonet.dns_server"));
        this.data = data;
    }

    BlockPos pos() {
        return data.pos();
    }

    void update(ServiceSyncPayload fresh) {
        String ip = ipBox != null ? ipBox.getValue() : null;
        String from = fromBox != null ? fromBox.getValue() : null;
        String to = toBox != null ? toBox.getValue() : null;
        String name = nameBox != null ? nameBox.getValue() : null;
        String rip = recIpBox != null ? recIpBox.getValue() : null;
        boolean ipChanged = fresh.ip() != data.ip();
        this.data = fresh;
        rebuild();
        if (ip != null && !ipChanged) {
            ipBox.setValue(ip);
        }
        if (from != null && fromBox != null) {
            fromBox.setValue(from);
            toBox.setValue(to);
        }
        if (name != null && nameBox != null) {
            nameBox.setValue(name);
            recIpBox.setValue(rip);
        }
        scroll = Math.max(0, Math.min(scroll, Math.max(0, rowsAll() - rows())));
    }

    private boolean dhcp() {
        return data.kind() == 0;
    }

    @Override
    protected void init() {
        height2 = Math.min(H, height - 4);
        left = (width - W) / 2;
        top = Math.max(2, (height - height2) / 2);
        rebuild();
    }

    private EditBox number(int x, int y, int w, int value, String hint) {
        EditBox b = new EditBox(font, x, y, w, 16, Component.empty());
        b.setMaxLength(3);
        b.setFilter(s -> s.matches("\\d{0,3}"));
        b.setValue(value > 0 ? String.valueOf(value) : "");
        b.setHint(Component.literal(hint).withStyle(ChatFormatting.DARK_GRAY));
        b.setEditable(data.owner());
        return addRenderableWidget(b);
    }

    private void rebuild() {
        clearWidgets();
        setFocused(null);
        boolean owner = data.owner();
        int prefix = font.width(data.subnet() + ".");
        // own address
        ipBox = number(left + 10 + prefix + 70, top + 44, 36, data.ip(), "2-254");
        Button save = addRenderableWidget(Button.builder(Component.translatable("horonet.router.save"), b ->
                        send(ServiceActionPayload.SET_IP, parse(ipBox), 0, ""))
                .bounds(left + W - 78, top + 44, 70, 16).build());
        save.active = owner;
        addRenderableWidget(Button.builder(Component.literal("?"),
                        b -> io.github.horonet.client.manual.ManualOpener.open(dhcp() ? "addresses" : "names"))
                .bounds(left + W - 22, top + 3, 16, 14).build());
        if (dhcp()) {
            Button on = addRenderableWidget(Button.builder(Component.translatable(data.enabled()
                            ? "horonet.service.on" : "horonet.service.off"),
                    b -> send(ServiceActionPayload.SET_ENABLED, data.enabled() ? 0 : 1, 0, ""))
                    .bounds(left + 10, top + 66, 90, 16).build());
            on.active = owner;
            fromBox = number(left + 150, top + 66, 30, data.poolStart(), "100");
            toBox = number(left + 196, top + 66, 30, data.poolEnd(), "199");
            Button pool = addRenderableWidget(Button.builder(Component.translatable("horonet.router.save"),
                    b -> send(ServiceActionPayload.SET_POOL, parse(fromBox), parse(toBox), ""))
                    .bounds(left + W - 62, top + 66, 54, 16).build());
            pool.active = owner;
            nameBox = null;
            recIpBox = null;
        } else {
            nameBox = new EditBox(font, left + 10, top + 66, 110, 16, Component.empty());
            nameBox.setMaxLength(24);
            nameBox.setFilter(s -> s.matches("[a-zA-Z0-9-]*"));
            nameBox.setHint(Component.translatable("horonet.service.name_hint").withStyle(ChatFormatting.DARK_GRAY));
            nameBox.setEditable(owner);
            addRenderableWidget(nameBox);
            recIpBox = number(left + 140 + prefix, top + 66, 30, 0, "10");
            Button add = addRenderableWidget(Button.builder(Component.translatable("horonet.service.add"), b -> {
                send(ServiceActionPayload.DNS_ADD, parse(recIpBox), 0, nameBox.getValue().strip());
                nameBox.setValue("");
                recIpBox.setValue("");
            }).bounds(left + W - 62, top + 66, 54, 16).build());
            add.active = owner;
            fromBox = null;
            toBox = null;
        }
    }

    private static int parse(EditBox b) {
        try {
            return b == null || b.getValue().isEmpty() ? 0 : Integer.parseInt(b.getValue());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private void send(int action, int a, int b, String text) {
        if (minecraft != null && minecraft.getConnection() != null) {
            PacketDistributor.sendToServer(new ServiceActionPayload(data.pos(), action, a, b, text));
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1f));
        }
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        super.renderBackground(g, mx, my, partial);
        g.pose().pushPose();
        g.pose().translate(left, top, 0f);
        PanelPainter.drawWindow(g, W, height2);
        g.pose().popPose();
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
        // is the router using this server?
        Component status;
        int color;
        if (data.ip() <= 0) {
            status = Component.translatable("horonet.service.no_ip");
            color = BAD;
        } else if (!data.linked()) {
            status = Component.translatable(dhcp() ? "horonet.service.not_linked_dhcp" : "horonet.service.not_linked_dns",
                    data.subnet() + "." + data.ip());
            color = 0xFFB08000;
        } else if (dhcp() && !data.enabled()) {
            status = Component.translatable("horonet.service.disabled");
            color = 0xFFB08000;
        } else {
            status = Component.translatable("horonet.service.linked", data.ssid());
            color = OK;
        }
        int y = top + 20;
        for (var line : font.split(status, W - 16)) {
            if (y < top + 42) {
                g.drawString(font, line, left + 8, y, color, false);
            }
            y += 10;
        }
        g.drawString(font, Component.translatable("horonet.service.own_ip"), left + 10, top + 48, GREY, false);
        g.drawString(font, data.subnet() + ".", left + 10 + 70, top + 48, TEXT, false);
        if (dhcp()) {
            g.drawString(font, Component.translatable("horonet.service.pool"), left + 106, top + 70, GREY, false);
            g.drawString(font, "–", left + 186, top + 70, TEXT, false);
            g.drawString(font, Component.translatable("horonet.service.leases"), left + 10, top + 90, GREY, false);
        } else {
            g.drawString(font, "→ " + data.subnet() + ".", left + 124, top + 70, TEXT, false);
            g.drawString(font, Component.translatable("horonet.service.records"), left + 10, top + 90, GREY, false);
        }
        drawRows(g, mx, my);
        g.pose().popPose();
    }

    private int rows() {
        return Math.max(1, (height2 - 112) / 12);
    }

    private int rowsAll() {
        return data.entries().size() + (dhcp() ? 0 : data.suggestions().size());
    }

    private void drawRows(GuiGraphics g, int mx, int my) {
        List<ServiceSyncPayload.Row> e = data.entries();
        int y = top + 102;
        int shown = 0;
        for (int i = scroll; i < rowsAll() && shown < rows(); i++, shown++) {
            boolean suggestion = i >= e.size();
            ServiceSyncPayload.Row r = suggestion ? data.suggestions().get(i - e.size()) : e.get(i);
            String addr = data.subnet() + "." + r.ip();
            if (dhcp()) {
                g.drawString(font, addr, left + 12, y, OK, false);
                g.drawString(font, font.plainSubstrByWidth(r.text(), 150), left + 110, y, TEXT, false);
            } else if (!suggestion) {
                g.drawString(font, font.plainSubstrByWidth(r.text(), 120), left + 12, y, TEXT, false);
                g.drawString(font, "→ " + addr, left + 140, y, OK, false);
                if (data.owner()) {
                    boolean hover = mx >= left + W - 22 && mx < left + W - 10 && my >= y - 1 && my < y + 10;
                    g.drawString(font, "x", left + W - 18, y, hover ? 0xFFAA0000 : GREY, false);
                }
            } else {
                // a device without a name: click to fill the form
                boolean hover = data.owner() && mx >= left + 10 && mx < left + W - 10 && my >= y - 1 && my < y + 10;
                g.drawString(font, Component.translatable("horonet.service.suggest", r.text(), addr),
                        left + 12, y, hover ? 0xFF3F6FB5 : 0xFF909090, false);
            }
            y += 12;
        }
        if (rowsAll() == 0) {
            g.drawString(font, Component.translatable(dhcp() ? "horonet.service.no_leases" : "horonet.service.no_records"),
                    left + 12, y, GREY, false);
        }
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && data.owner() && !dhcp()) {
            List<ServiceSyncPayload.Row> e = data.entries();
            int y = top + 102;
            int shown = 0;
            for (int i = scroll; i < rowsAll() && shown < rows(); i++, shown++) {
                boolean suggestion = i >= e.size();
                if (my >= y - 1 && my < y + 10) {
                    if (!suggestion && mx >= left + W - 22 && mx < left + W - 10) {
                        send(ServiceActionPayload.DNS_REMOVE, e.get(i).ip(), 0, "");
                        return true;
                    }
                    if (suggestion && nameBox != null) {
                        ServiceSyncPayload.Row r = data.suggestions().get(i - e.size());
                        nameBox.setValue(r.text());
                        recIpBox.setValue(String.valueOf(r.ip()));
                        return true;
                    }
                }
                y += 12;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        scroll = Math.max(0, Math.min(Math.max(0, rowsAll() - rows()), scroll - (int) Math.signum(dy)));
        return true;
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
