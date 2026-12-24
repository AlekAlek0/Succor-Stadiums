package net.alek.succorstadiums.network.item.weapons.ranged;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import net.alek.succorstadiums.item.weapons.ranged.ArachnoArcanaCrossbowItem;

// ArachnoArcanaReloadHandler class
public class ArachnoArcanaReloadHandler {

    // Run the reload on the server thread, where it is safe to change the player's items and mana
    public static void register() {
        ServerPlayNetworking.registerGlobalReceiver(ArachnoArcanaReloadPayload.TYPE, (payload, context) ->
                context.server().execute(() -> ArachnoArcanaCrossbowItem.tryInstantReload(context.player())));
    }
}
