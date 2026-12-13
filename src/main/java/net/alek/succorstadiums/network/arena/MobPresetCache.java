package net.alek.succorstadiums.network.arena;

import java.util.List;

// Client-side copy of the server's mob loadout presets, filled by MobPresetsPayload and read by AddMobScreen
public class MobPresetCache {

    private static volatile List<MobPresetsPayload.PresetEntry> presets = List.of();

    public static void set(List<MobPresetsPayload.PresetEntry> newPresets) {
        presets = List.copyOf(newPresets);
    }

    public static List<MobPresetsPayload.PresetEntry> get() {
        return presets;
    }
}
