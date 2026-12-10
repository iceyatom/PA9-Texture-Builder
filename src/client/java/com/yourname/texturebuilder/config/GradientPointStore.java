package com.yourname.texturebuilder.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import com.yourname.texturebuilder.TextureBuilder;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.world.level.storage.LevelResource;

/**
 * Gradient points, saved separately for each world in
 * {@code config/texturebuilder_gradient_points.toml}, so points set in one world never show up in
 * another.
 *
 * <p>A world is identified by its save folder name in singleplayer
 * ({@code singleplayer:New World}) and by the server address in multiplayer
 * ({@code server:mc.example.com}). Each world keeps one start/end pair plus the dimension it was
 * set in, as before.
 */
public final class GradientPointStore {
    private static final String FILE_NAME = "texturebuilder_gradient_points.toml";

    /** One world's points. {@code start == null} means no points. */
    public static final class Points {
        /** Start block {x, y, z}, or {@code null} when unset. */
        public int[] start;
        /** End block {x, y, z}, or {@code null} when unset. */
        public int[] end;
        /** Dimension id the points were set in, e.g. {@code minecraft:overworld}; empty when unset. */
        public String dimension = "";

        public void clear() {
            start = null;
            end = null;
            dimension = "";
        }
    }

    /** World key to points, in file order. */
    private static Map<String, Points> worlds = new LinkedHashMap<>();

    private GradientPointStore() {
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve(FILE_NAME);
    }

    /**
     * The key for the world the client is in, or {@code null} with no world loaded (e.g. the
     * config screen opened from the title screen).
     */
    public static String worldKey(Minecraft client) {
        if (client.level == null) {
            return null;
        }
        IntegratedServer server = client.getSingleplayerServer();
        if (server != null) {
            Path folder = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName();
            return folder == null ? null : "singleplayer:" + folder;
        }
        ServerData data = client.getCurrentServer();
        if (data != null && data.ip != null && !data.ip.isBlank()) {
            return "server:" + data.ip.trim().toLowerCase(java.util.Locale.ROOT);
        }
        return null;
    }

    /**
     * The current world's points, created empty if this world has none yet, or {@code null} with
     * no world loaded.
     */
    public static Points current(Minecraft client) {
        String key = worldKey(client);
        return key == null ? null : worlds.computeIfAbsent(key, k -> new Points());
    }

    /** Reads the file; a missing or unreadable file gives no points anywhere. */
    public static void load() {
        Map<String, Points> loaded = new LinkedHashMap<>();
        Path path = path();
        if (Files.exists(path)) {
            try {
                Points points = null;
                for (String raw : Files.readAllLines(path, StandardCharsets.UTF_8)) {
                    String line = raw.trim();
                    if (line.isEmpty() || line.startsWith("#")) {
                        continue;
                    }
                    if (line.startsWith("[")) {
                        String key = parseTableKey(line);
                        points = key == null ? null : loaded.computeIfAbsent(key, k -> new Points());
                        continue;
                    }
                    int eq = line.indexOf('=');
                    if (points == null || eq < 0) {
                        continue;
                    }
                    String key = line.substring(0, eq).trim();
                    String value = line.substring(eq + 1).trim();
                    try {
                        switch (key) {
                            case "start" -> points.start = parsePoint(value);
                            case "end" -> points.end = parsePoint(value);
                            case "dimension" -> points.dimension = unquote(value);
                            default -> TextureBuilder.LOGGER.warn(
                                    "[TextureBuilder] Unknown gradient point key '{}' ignored", key);
                        }
                    } catch (IllegalArgumentException e) {
                        TextureBuilder.LOGGER.warn("[TextureBuilder] Invalid gradient point value '{}' for '{}'",
                                value, key);
                    }
                }
            } catch (IOException e) {
                TextureBuilder.LOGGER.warn("[TextureBuilder] Failed to read {}", path, e);
            }
        }
        for (Points p : loaded.values()) {
            if (p.start == null) {
                p.clear(); // No end point without a start point.
            }
            if (p.dimension == null) {
                p.dimension = "";
            }
        }
        worlds = loaded;
    }

    /** Writes every world that has points. */
    public static void save() {
        StringBuilder out = new StringBuilder("""
                # PA9 TextureBuilder gradient points, saved separately for each world.
                # Set with the "Set Gradient Point" keybind; one table per world:
                #   ["singleplayer:<save folder name>"] or ["server:<server address>"]
                # start/end are [x, y, z] ([] = unset); dimension is where they were set.
                """);
        for (Map.Entry<String, Points> e : worlds.entrySet()) {
            Points p = e.getValue();
            if (p.start == null) {
                continue;
            }
            out.append('\n')
                    .append("[\"").append(escape(e.getKey())).append("\"]\n")
                    .append("start = ").append(ModConfig.formatPoint(p.start)).append('\n')
                    .append("end = ").append(ModConfig.formatPoint(p.end)).append('\n')
                    .append("dimension = \"").append(escape(p.dimension)).append("\"\n");
        }
        try {
            Files.createDirectories(path().getParent());
            Files.writeString(path(), out.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            TextureBuilder.LOGGER.warn("[TextureBuilder] Failed to write {}", path(), e);
        }
    }

    /** {@code ["some key"]} to {@code some key}; {@code null} if the header isn't a quoted key. */
    private static String parseTableKey(String line) {
        int close = line.lastIndexOf(']');
        if (close < 1) {
            return null;
        }
        String inner = line.substring(1, close).trim();
        return inner.startsWith("\"") ? unquote(inner) : null;
    }

    private static int[] parsePoint(String value) {
        String inner = value.replace("[", "").replace("]", "").trim();
        int hash = inner.indexOf('#');
        if (hash >= 0) {
            inner = inner.substring(0, hash).trim();
        }
        if (inner.isEmpty()) {
            return null;
        }
        String[] parts = inner.split(",");
        if (parts.length != 3) {
            throw new IllegalArgumentException(value);
        }
        int[] p = new int[3];
        for (int i = 0; i < 3; i++) {
            p[i] = Integer.parseInt(parts[i].trim());
        }
        return p;
    }

    /** Reads a {@code "quoted"} TOML string, undoing {@link #escape}. */
    private static String unquote(String value) {
        if (!value.startsWith("\"")) {
            return value;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == '\\' && i + 1 < value.length()) {
                sb.append(value.charAt(++i));
            } else if (c == '"') {
                break;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
