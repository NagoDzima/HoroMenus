package io.github.holomenus.client;

import io.github.holomenus.network.MenuSnapshot;
import io.github.holomenus.network.SlotView;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;

/**
 * How a window is drawn: either with the real vanilla background texture
 * (known vanilla menus) or as a procedurally drawn vanilla-style window
 * that fits around the slots (modded menus: Oritech, Iron Chests, ...).
 */
final class Layout {
    enum Kind { CHEST, TEXTURE, INVENTORY, PROCEDURAL }
    enum TitleAlign { LEFT, CENTER, NONE }

    final Kind kind;
    final int width;
    final int height;
    final int rows;                       // CHEST only
    @Nullable final ResourceLocation texture;
    final TitleAlign titleAlign;
    final int titleX;
    final int titleY;
    final boolean inventoryLabel;
    final int inventoryLabelY;
    /** Sprite folder for furnace progress, e.g. "container/furnace"; null for non-furnaces. */
    @Nullable final String furnaceSprites;

    private Layout(Kind kind, int width, int height, int rows, @Nullable ResourceLocation texture,
                   TitleAlign titleAlign, int titleX, int titleY, boolean inventoryLabel, int inventoryLabelY,
                   @Nullable String furnaceSprites) {
        this.kind = kind;
        this.width = width;
        this.height = height;
        this.rows = rows;
        this.texture = texture;
        this.titleAlign = titleAlign;
        this.titleX = titleX;
        this.titleY = titleY;
        this.inventoryLabel = inventoryLabel;
        this.inventoryLabelY = inventoryLabelY;
        this.furnaceSprites = furnaceSprites;
    }

    private static ResourceLocation gui(String name) {
        return ResourceLocation.withDefaultNamespace("textures/gui/container/" + name + ".png");
    }

    static final ResourceLocation GENERIC_54 = gui("generic_54");

    private static Layout textured(String tex, int w, int h, TitleAlign align, int titleX, int titleY) {
        return new Layout(Kind.TEXTURE, w, h, 0, gui(tex), align, titleX, titleY, true, h - 94, null);
    }

    private static Layout standard(String tex) {
        return textured(tex, 176, 166, TitleAlign.LEFT, 8, 6);
    }

    private static Layout centered(String tex) {
        return textured(tex, 176, 166, TitleAlign.CENTER, 0, 6);
    }

    private static Layout furnace(String name) {
        return new Layout(Kind.TEXTURE, 176, 166, 0, gui(name), TitleAlign.CENTER, 0, 6, true, 166 - 94,
                "container/" + name);
    }

    static Layout of(MenuSnapshot snapshot) {
        ResourceLocation type = snapshot.type();
        List<SlotView> slots = snapshot.slots();
        if ("holomenus".equals(type.getNamespace()) && "inventory".equals(type.getPath())) {
            return new Layout(Kind.INVENTORY, 176, 166, 0, gui("inventory"), TitleAlign.NONE, 0, 0, false, 0, null);
        }
        if ("minecraft".equals(type.getNamespace())) {
            String p = type.getPath();
            if (p.startsWith("generic_9x")) {
                int rows = Math.max(1, Math.min(6, p.charAt(p.length() - 1) - '0'));
                int h = 114 + rows * 18;
                return new Layout(Kind.CHEST, 176, h, rows, GENERIC_54, TitleAlign.LEFT, 8, 6, true, h - 94, null);
            }
            switch (p) {
                case "generic_3x3": return centered("dispenser");
                case "crafting": return textured("crafting_table", 176, 166, TitleAlign.LEFT, 29, 6);
                case "furnace": return furnace("furnace");
                case "blast_furnace": return furnace("blast_furnace");
                case "smoker": return furnace("smoker");
                case "hopper": return textured("hopper", 176, 133, TitleAlign.LEFT, 8, 6);
                case "shulker_box": return standard("shulker_box");
                case "brewing_stand": return centered("brewing_stand");
                case "anvil": return textured("anvil", 176, 166, TitleAlign.LEFT, 60, 6);
                case "grindstone": return standard("grindstone");
                case "smithing": return textured("smithing", 176, 166, TitleAlign.LEFT, 44, 15);
                case "cartography_table": return standard("cartography_table");
                case "stonecutter": return standard("stonecutter");
                case "loom": return standard("loom");
                case "enchantment": return standard("enchanting_table");
                default: break;
            }
        }
        return procedural(slots);
    }

    /** A vanilla-looking window sized to fit all slots. */
    private static Layout procedural(List<SlotView> slots) {
        int maxX = 0;
        int maxY = 0;
        int playerInvTop = Integer.MAX_VALUE;
        for (SlotView s : slots) {
            maxX = Math.max(maxX, s.x() + 16);
            maxY = Math.max(maxY, s.y() + 16);
            if (s.playerInv()) {
                playerInvTop = Math.min(playerInvTop, s.y());
            }
        }
        int w = Math.max(120, Math.min(400, maxX + 8));
        int h = Math.max(60, Math.min(400, maxY + 8));
        if (playerInvTop != Integer.MAX_VALUE) {
            w = Math.max(w, 176);
        }
        boolean invLabel = playerInvTop != Integer.MAX_VALUE && playerInvTop >= 28;
        return new Layout(Kind.PROCEDURAL, w, h, 0, null, TitleAlign.LEFT, 8, 6, invLabel, playerInvTop - 11, null);
    }
}
