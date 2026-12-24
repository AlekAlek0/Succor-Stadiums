package net.alek.succorstadiums.client;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.CrossbowItem;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import net.alek.succorstadiums.network.item.weapons.ranged.ArachnoArcanaReloadPayload;
import net.alek.succorstadiums.network.arena.OpenMobArenaRequestPayload;
import net.alek.succorstadiums.network.backpack.OpenBackpackPayload;
import net.alek.succorstadiums.config.SuccorStadiumsConfigScreen;
import net.alek.succorstadiums.item.ModItems;

public class KeyInputHandler {

    public static void register() {

        // Runs at the start of the tick, before vanilla throws away left clicks made while using an item
        ClientTickEvents.START_CLIENT_TICK.register(client -> {
            LocalPlayer player = client.player;
            if (player == null || client.gui.screen() != null) return;

            // Left click while drawing an unloaded Arachno-Arcana Crossbow asks the server to instantly reload it
            if (player.isUsingItem()
                    && player.getUseItem().is(ModItems.ARACHNO_ARCANA_CROSSBOW)
                    && !CrossbowItem.isCharged(player.getUseItem())) {
                boolean clicked = false;
                while (client.options.keyAttack.consumeClick()) {
                    clicked = true;
                }
                if (clicked) {
                    ClientPlayNetworking.send(new ArachnoArcanaReloadPayload());
                }
            }
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {

            while (ModKeyBindings.OPEN_CONFIG.consumeClick()) {
                client.gui.setScreen(
                        SuccorStadiumsConfigScreen.create(client.gui.screen())
                );
            }

            while (ModKeyBindings.OPEN_MOB_ARENA_GUI.consumeClick()) {
                ClientPlayNetworking.send(new OpenMobArenaRequestPayload());
            }

            while (ModKeyBindings.OPEN_BACKPACK.consumeClick()) {
                ClientPlayNetworking.send(new OpenBackpackPayload());
            }
        });
    }
}
