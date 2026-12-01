package io.github.holomenus.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import io.github.holomenus.HoloMenus;
import io.github.holomenus.network.MenuSnapshot;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

/** One window of a hologram, painted into its own off-screen texture. */
final class Sheet {
    final ResourceLocation textureId;
    @Nullable MenuSnapshot snapshot;
    @Nullable Layout layout;
    boolean dirty;

    @Nullable TextureTarget target;
    @Nullable PanelTexture texture;

    Sheet(int entityId, int index) {
        this.textureId = ResourceLocation.fromNamespaceAndPath(HoloMenus.MODID, "panel/" + entityId + "/" + index);
    }

    void update(MenuSnapshot snap) {
        if (snapshot == null || !snap.sameAs(snapshot)) {
            snapshot = snap;
            layout = Layout.of(snap);
            dirty = true;
        }
    }

    boolean ready() {
        return texture != null && target != null && layout != null;
    }

    void release() {
        if (texture != null) {
            Minecraft.getInstance().getTextureManager().release(textureId);
            texture = null;
        }
        if (target != null) {
            target.destroyBuffers();
            target = null;
        }
    }
}
