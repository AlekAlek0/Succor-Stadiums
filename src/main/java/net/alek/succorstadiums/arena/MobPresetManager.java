package net.alek.succorstadiums.arena;

import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.server.MinecraftServer;

import com.google.gson.reflect.TypeToken;
import com.google.gson.GsonBuilder;
import org.slf4j.LoggerFactory;
import com.google.gson.Gson;
import org.slf4j.Logger;

import java.lang.reflect.Type;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.io.FileReader;
import java.io.FileWriter;
import java.nio.file.Path;
import java.util.TreeMap;
import java.io.Reader;
import java.io.Writer;
import java.util.List;
import java.util.Map;

import static net.alek.succorstadiums.SuccorStadiums.MOD_ID;

/**
 * Keeps the mob loadout presets made in the Add Mob form. They are saved per world in
 * succorstadiums/presets.json, next to arenas.json, so every admin on the server shares them.
 */
public class MobPresetManager {

    private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** Most presets a world can hold, so a bad client can't fill the file endlessly. */
    public static final int MAX_PRESETS = 200;
    /** Longest preset name allowed (the Add Mob form uses the same limit). */
    public static final int MAX_NAME_LENGTH = net.alek.succorstadiums.network.arena.MobPresetsPayload.MAX_NAME_LENGTH;

    // Sorted by name, ignoring case, so "iron knight" and "Iron Knight" are the same preset
    private static final Map<String, MobPreset> presets = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private static Path saveFile;

    // Called on server start, after MobArenaManager.init has made the succorstadiums folder
    public static void init(MinecraftServer server) {
        Path dir = server.getWorldPath(LevelResource.ROOT).resolve("succorstadiums");
        saveFile = dir.resolve("presets.json");
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            LOGGER.error("Failed to create preset directory: ", e);
        }
        load();
    }

    /** Every preset, A to Z. */
    public static List<MobPreset> getAll() {
        return new ArrayList<>(presets.values());
    }

    /**
     * Adds a preset, or replaces the one with the same name (ignoring case).
     * Returns false if the world is already at MAX_PRESETS and this would be a new one.
     */
    public static boolean put(MobPreset preset) {
        if (!presets.containsKey(preset.getName()) && presets.size() >= MAX_PRESETS) return false;
        presets.remove(preset.getName()); // so a new capitalization of the name replaces the old one
        presets.put(preset.getName(), preset);
        save();
        return true;
    }

    public static void remove(String name) {
        if (presets.remove(name) != null) save();
    }

    private static void save() {
        if (saveFile == null) return;
        try (Writer writer = new FileWriter(saveFile.toFile())) {
            GSON.toJson(new ArrayList<>(presets.values()), writer);
        } catch (IOException e) {
            LOGGER.error("Failed to save mob presets: ", e);
        }
    }

    private static void load() {
        presets.clear(); // a different world was maybe loaded before this one
        if (!Files.exists(saveFile)) return;
        try (Reader reader = new FileReader(saveFile.toFile())) {
            Type listType = new TypeToken<List<MobPreset>>() {}.getType();
            List<MobPreset> list = GSON.fromJson(reader, listType);
            if (list != null) {
                for (MobPreset p : list) {
                    if (p != null && !p.getName().isBlank()) presets.put(p.getName(), p);
                }
            }
        } catch (Exception e) {
            LOGGER.error("Failed to load mob presets: ", e);
        }
    }
}
