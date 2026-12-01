package io.github.holomenus.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Exposes the colour buffer of an off-screen framebuffer as a normal texture,
 * so it can be used with vanilla RenderTypes. The framebuffer owns the GL texture.
 */
final class PanelTexture extends AbstractTexture {
    void setTarget(RenderTarget target) {
        this.id = target.getColorTextureId();
    }

    @Override
    public void load(ResourceManager resourceManager) {
        // nothing to load: the content is painted by PanelPainter
    }

    @Override
    public void releaseId() {
        // do not delete the GL texture here, RenderTarget.destroyBuffers() does that
        this.id = -1;
    }
}
