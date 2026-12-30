package net.alek.succorstadiums.network.arena;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;

import io.netty.buffer.ByteBuf;

import org.jspecify.annotations.NonNull;

import java.util.List;

import net.alek.succorstadiums.arena.MobPresetManager;
import net.alek.succorstadiums.arena.MobPreset;
import net.alek.succorstadiums.SuccorStadiums;

// Server -> client: every mob loadout preset, sent when the arena GUI opens and after each preset change
public record MobPresetsPayload(List<PresetEntry> presets) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<MobPresetsPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "mob_presets"));

    // Writes and reads a list of text, used for the armor items
    private static final StreamCodec<ByteBuf, List<String>> STRING_LIST =
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list());

    /** Longest preset name allowed, on both the client form and the server. */
    public static final int MAX_NAME_LENGTH = 32;

    /**
     * One preset as it travels over the network. Never null: "" means an empty slot or no effects.
     * armorItems is always 4 entries: helmet, chestplate, leggings, boots.
     */
    public record PresetEntry(String name, String mainHandItem, String offHandItem, List<String> armorItems,
                              String potionEffects, String enchantments) {

        public static PresetEntry of(MobPreset p) {
            return new PresetEntry(p.getName(), p.getMainHandItem(), p.getOffHandItem(), p.getArmorItems(),
                    p.getPotionEffects(), p.getEnchantments());
        }

        public void write(FriendlyByteBuf buf) {
            buf.writeUtf(name);
            buf.writeUtf(mainHandItem);
            buf.writeUtf(offHandItem);
            STRING_LIST.encode(buf, armorItems);
            buf.writeUtf(potionEffects);
            buf.writeUtf(enchantments);
        }

        public static PresetEntry read(FriendlyByteBuf buf) {
            return new PresetEntry(buf.readUtf(), buf.readUtf(), buf.readUtf(),
                    STRING_LIST.decode(buf),
                    buf.readUtf(), buf.readUtf());
        }
    }

    // Writes and reads one preset, using PresetEntry's own write and read methods
    private static final StreamCodec<FriendlyByteBuf, PresetEntry> ENTRY_CODEC =
            StreamCodec.ofMember(PresetEntry::write, PresetEntry::read);

    // Sends every preset: list() repeats ENTRY_CODEC for the whole list
    public static final StreamCodec<FriendlyByteBuf, MobPresetsPayload> CODEC = StreamCodec.composite(
            ENTRY_CODEC.apply(ByteBufCodecs.list()), MobPresetsPayload::presets,
            MobPresetsPayload::new
    );

    /** Builds the payload from the presets the server has saved. */
    public static MobPresetsPayload fromServer() {
        return new MobPresetsPayload(MobPresetManager.getAll().stream().map(PresetEntry::of).toList());
    }

    @Override
    public CustomPacketPayload.@NonNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
