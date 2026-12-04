package io.github.horonet.client.manual;

import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;

/** Opens the guide book (optionally at a chapter), going back to the screen it was opened from. */
public final class ManualOpener {
    private ManualOpener() {}

    public static void open(@Nullable String chapter) {
        Minecraft mc = Minecraft.getInstance();
        mc.setScreen(new ManualScreen(chapter, mc.screen));
    }
}
