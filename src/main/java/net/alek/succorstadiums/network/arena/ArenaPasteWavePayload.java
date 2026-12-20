package net.alek.succorstadiums.network.arena;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;

import org.jspecify.annotations.NonNull;

import java.util.List;

import net.alek.succorstadiums.SuccorStadiums;

/**
 * Client to server: add a copy of a wave to an arena (copy / paste / duplicate in the arena GUI).
 *
 * @param position wave number the copy should get (1 = first); 0 adds it at the end
 */
public record ArenaPasteWavePayload(String targetArenaName, String waveName, int delaySeconds,
                                    List<ArenaDataPayload.MobEntry> mobs,
                                    List<ArenaDataPayload.RewardEntry> rewards, int position) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<ArenaPasteWavePayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "arena_paste_wave"));

    public static final StreamCodec<FriendlyByteBuf, ArenaPasteWavePayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeUtf(p.targetArenaName());
                buf.writeUtf(p.waveName() == null ? "" : p.waveName());
                buf.writeInt(p.delaySeconds());
                ArenaDataPayload.writeMobs(buf, p.mobs());
                ArenaDataPayload.writeRewards(buf, p.rewards());
                buf.writeInt(p.position());
            },
            buf -> {
                String targetArena = buf.readUtf();
                String waveName = buf.readUtf();
                int delaySeconds = buf.readInt();
                List<ArenaDataPayload.MobEntry> mobs = ArenaDataPayload.readMobs(buf);
                List<ArenaDataPayload.RewardEntry> rewards = ArenaDataPayload.readRewards(buf);
                int position = buf.readInt();
                return new ArenaPasteWavePayload(targetArena, waveName.isEmpty() ? null : waveName, delaySeconds,
                        mobs, rewards, position);
            }
    );

    @Override
    public CustomPacketPayload.@NonNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
