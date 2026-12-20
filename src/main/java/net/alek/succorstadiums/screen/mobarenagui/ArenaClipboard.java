package net.alek.succorstadiums.screen.mobarenagui;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Util;

import org.jspecify.annotations.Nullable;

import java.util.List;

import net.alek.succorstadiums.network.arena.ArenaDataPayload;

/**
 * What the Mob Arena GUI has copied: a wave, a mob or a list of rewards.
 * <p>
 * The fields are static, so they belong to the game session rather than one open screen: close the
 * GUI, open it again, and you can still paste a wave you copied from another arena.
 * <p>
 * Text (names, IDs) goes to the real system clipboard instead, through {@link #setText}.
 */
final class ArenaClipboard {

    /** The copied wave, or null when none has been copied. */
    static ArenaDataPayload.@Nullable WaveEntry wave = null;
    /** The arena the wave was copied from (its row gets an outline). */
    static @Nullable String waveFromArena = null;
    /** The copied mob, or null. */
    static ArenaDataPayload.@Nullable MobEntry mob = null;
    /** The copied reward list, or null. */
    static @Nullable List<ArenaDataPayload.RewardEntry> rewards = null;

    /** Private: this class is never created, it only holds static fields and methods. */
    private ArenaClipboard() {}

    /** The system clipboard's text (what Ctrl+V would paste). */
    static String text() {
        return Minecraft.getInstance().keyboardHandler.getClipboard();
    }

    /** Puts text on the system clipboard, so it can be pasted anywhere (even outside the game). */
    static void setText(String text) {
        Minecraft.getInstance().keyboardHandler.setClipboard(text);
    }

    /** Shortcut text for a menu hint: "Ctrl+C" on Windows / Linux, "Cmd+C" on a Mac. */
    static String shortcut(String key) {
        return (Util.getPlatform() == Util.OS.OSX ? "Cmd+" : "Ctrl+") + key;
    }
}
