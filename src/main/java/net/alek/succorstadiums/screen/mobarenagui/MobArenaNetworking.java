package net.alek.succorstadiums.screen.mobarenagui;

import net.minecraft.client.Minecraft;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.alek.succorstadiums.network.arena.MobPresetsPayload;
import net.alek.succorstadiums.network.arena.ArenaDataPayload;
import net.alek.succorstadiums.network.arena.MobPresetCache;

/**
 * The client side of the Mob Arena packets: what the game does when the server sends arena data.
 * <p>
 * Packets arrive on the network thread, but the GUI may only be touched on the game's main
 * (client) thread. So each receiver hands its work to {@code context.client().execute(...)},
 * which runs it on the main thread at the next chance.
 */
public class MobArenaNetworking {

    /** Registers the packet receivers. Called once when the client starts. */
    public static void register() {

        // The arena list: passed to the Mob Arena GUI, if it's the screen that's open
        ClientPlayNetworking.registerGlobalReceiver(ArenaDataPayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    if (Minecraft.getInstance().gui.screen() instanceof MobArenaScreen screen) {
                        screen.receiveData(payload);
                    }
                })
        );

        // Mob loadout presets: kept in a cache for the mob editor, which is redrawn if it's open
        ClientPlayNetworking.registerGlobalReceiver(MobPresetsPayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    MobPresetCache.set(payload.presets());
                    if (Minecraft.getInstance().gui.screen() instanceof MobArenaScreen screen) {
                        screen.presetsChanged();
                    }
                })
        );
    }
}
