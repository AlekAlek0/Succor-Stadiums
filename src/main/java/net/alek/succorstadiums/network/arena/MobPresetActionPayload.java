package net.alek.succorstadiums.network.arena;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;

import org.jspecify.annotations.NonNull;

import java.util.List;

import net.alek.succorstadiums.SuccorStadiums;

// Client -> server: save a mob loadout preset (replacing one with the same name), or delete one by name
public record MobPresetActionPayload(boolean delete, MobPresetsPayload.PresetEntry preset) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<MobPresetActionPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "mob_preset_action"));

    public static final StreamCodec<FriendlyByteBuf, MobPresetActionPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeBoolean(p.delete());
                p.preset().write(buf);
            },
            buf -> new MobPresetActionPayload(buf.readBoolean(), MobPresetsPayload.PresetEntry.read(buf))
    );

    public static MobPresetActionPayload save(MobPresetsPayload.PresetEntry preset) {
        return new MobPresetActionPayload(false, preset);
    }

    public static MobPresetActionPayload delete(String name) {
        return new MobPresetActionPayload(true,
                new MobPresetsPayload.PresetEntry(name, "", "", List.of("", "", "", ""), "", ""));
    }

    @Override
    public CustomPacketPayload.@NonNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
