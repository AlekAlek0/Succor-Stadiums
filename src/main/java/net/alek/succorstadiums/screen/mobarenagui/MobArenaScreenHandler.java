package net.alek.succorstadiums.screen.mobarenagui;

import net.alek.succorstadiums.network.arena.ArenaDataPayload;
import net.alek.succorstadiums.network.arena.MobPresetCache;
import net.alek.succorstadiums.network.arena.MobPresetsPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

public class MobArenaScreenHandler {

    public static void register() {

        ClientPlayNetworking.registerGlobalReceiver(ArenaDataPayload.TYPE, (payload, context) ->
                context.client().execute(() -> {
                    if (Minecraft.getInstance().gui.screen() instanceof MobArenaScreen screen) {
                        screen.receiveData(payload);
                    }
                })
        );

        // Mob loadout presets: kept in a cache for the Add Mob form, which is redrawn if it's open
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
