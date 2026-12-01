package io.github.holomenus.client;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import javax.annotation.Nullable;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Where you dragged each kind of window to, relative to its normal centred position.
 * Stored in config/holomenus-windows.properties, one line per menu type.
 */
final class WindowOffsets {
    private static final Map<String, int[]> OFFSETS = new HashMap<>();
    private static boolean loaded;

    private WindowOffsets() {}

    private static Path file() {
        return FMLPaths.CONFIGDIR.get().resolve("holomenus-windows.properties");
    }

    @Nullable
    static int[] get(String key) {
        load();
        return OFFSETS.get(key);
    }

    static void add(String key, int dx, int dy) {
        load();
        int[] o = OFFSETS.computeIfAbsent(key, k -> new int[2]);
        o[0] += dx;
        o[1] += dy;
    }

    static void reset(String key) {
        load();
        OFFSETS.remove(key);
        save();
    }

    static void save() {
        Properties props = new Properties();
        for (Map.Entry<String, int[]> e : OFFSETS.entrySet()) {
            props.setProperty(e.getKey(), e.getValue()[0] + "," + e.getValue()[1]);
        }
        try (Writer writer = Files.newBufferedWriter(file())) {
            props.store(writer, "Holo Menus: window offsets (delete a line to reset that window)");
        } catch (IOException ignored) {
            // not critical: positions just will not be remembered
        }
    }

    private static void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        Path path = file();
        if (!Files.exists(path)) {
            return;
        }
        Properties props = new Properties();
        try (Reader reader = Files.newBufferedReader(path)) {
            props.load(reader);
        } catch (IOException e) {
            return;
        }
        for (String key : props.stringPropertyNames()) {
            String[] parts = props.getProperty(key).split(",");
            if (parts.length == 2) {
                try {
                    OFFSETS.put(key, new int[] {Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim())});
                } catch (NumberFormatException ignored) {
                    // skip broken line
                }
            }
        }
    }
}
