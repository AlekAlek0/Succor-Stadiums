package net.alek.succorstadiums.registries;

import net.fabricmc.fabric.api.registry.FuelValueEvents;

import net.alek.succorstadiums.SuccorStadiums;
import net.alek.succorstadiums.item.ModItems;

// ModFuels
public class ModFuels {


    public static void registerModFuels() {

        SuccorStadiums.LOGGER.info("Registering Mod Fuels for " + SuccorStadiums.MOD_ID);

        FuelValueEvents.BUILD.register((builder, context) -> {
            builder.add(ModItems.BLUE_CLOTH_SCRAP, 20 * 25 ); // 25 Seconds
            builder.add(ModItems.RED_CLOTH_SCRAP, 20 * 15 ); // 15 Seconds






        });
    }
}
