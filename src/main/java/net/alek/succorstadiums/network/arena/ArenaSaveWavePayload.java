package net.alek.succorstadiums.network.arena;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;

import org.jspecify.annotations.NonNull;

import java.util.List;

import net.alek.succorstadiums.SuccorStadiums;

/**
 * Client to server: Save Wave in the wave editor. Carries the whole wave (name, delay, mobs and
 * rewards), and the server replaces the wave's contents with it. The editor works on a draft
 * copy, so nothing reaches the server until this is sent.
 *
 * @param waveName     empty for no custom name ("Wave 3")
 * @param delaySeconds -1 to use the arena's default delay
 */
public record ArenaSaveWavePayload(String arenaName, int waveNumber, String waveName, int delaySeconds,
                                   List<ArenaDataPayload.MobEntry> mobs,
                                   List<ArenaDataPayload.RewardEntry> rewards) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<ArenaSaveWavePayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "arena_save_wave"));

    public static final StreamCodec<FriendlyByteBuf, ArenaSaveWavePayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeUtf(p.arenaName());
                buf.writeInt(p.waveNumber());
                buf.writeUtf(p.waveName() == null ? "" : p.waveName());
                buf.writeInt(p.delaySeconds());
                ArenaDataPayload.writeMobs(buf, p.mobs());
                ArenaDataPayload.writeRewards(buf, p.rewards());
            },
            buf -> new ArenaSaveWavePayload(
                    buf.readUtf(),
                    buf.readInt(),
                    buf.readUtf(),
                    buf.readInt(),
                    ArenaDataPayload.readMobs(buf),
                    ArenaDataPayload.readRewards(buf))
    );

    @Override
    public CustomPacketPayload.@NonNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
