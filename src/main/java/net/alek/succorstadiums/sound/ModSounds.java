package net.alek.succorstadiums.sound;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.core.Registry;

import net.alek.succorstadiums.SuccorStadiums;

public class ModSounds {

    public static final SoundEvent AQUAONDUIT_USE = registerSound("aquaonduit_use");
    public static final SoundEvent FIRECHARGED_CANE_USE = registerSound("firecharged_cane_use");
    public static final SoundEvent MAGIC_THISTLE_CHARGING = registerSound("magic_thistle_charging");
    public static final SoundEvent THISTLE_PROJECTILE_CHARGED_HIT = registerSound("thistle_projectile_charged_hit");
    public static final SoundEvent THISTLE_PROJECTILE_UNCHARGED_HIT = registerSound("thistle_projectile_uncharged_hit");
    public static final SoundEvent SPROUT_SICKLE_USE = registerSound("sprout_sickle_use");
    public static final SoundEvent GREAT_SWORD_OF_THE_FOREST_USE = registerSound("great_sword_of_the_forest_use");
    public static final SoundEvent RAZOR_THORN_USE = registerSound("razor_thorn_use");
    public static final SoundEvent RAZOR_THORN_HIT = registerSound("razor_thorn_hit");
    public static final SoundEvent ROSEBOUND_TOME_USE = registerSound("rosebound_tome_use");

    public static final SoundEvent ARACHNO_CARAPACE_ARMOR_EQUIP = registerSound("arachno_carapace_armor_equip");

    private static SoundEvent registerSound(String id) {
        Identifier identifier = Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, id);
        return Registry.register(BuiltInRegistries.SOUND_EVENT, identifier, SoundEvent.createVariableRangeEvent(identifier));
    }

    public static void registerModSounds() {

        SuccorStadiums.LOGGER.info("Registering Mod Sounds for " + SuccorStadiums.MOD_ID);

    }
}