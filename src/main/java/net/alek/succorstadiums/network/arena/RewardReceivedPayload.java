package net.alek.succorstadiums.network.arena;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;

import org.jspecify.annotations.NonNull;

import net.alek.succorstadiums.SuccorStadiums;

// Server -> client: an item reward was just given to this player, so the client shows the reward toast
public record RewardReceivedPayload(Identifier itemId, int count) implements CustomPacketPayload {

    // The packet's unique ID, so the game knows which receiver handles it
    public static final CustomPacketPayload.Type<RewardReceivedPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "reward_received"));

    // Writes the item ID and count into the packet on the server, and reads them back on the client
    public static final StreamCodec<FriendlyByteBuf, RewardReceivedPayload> CODEC = StreamCodec.of(
            (buf, p) -> {
                buf.writeIdentifier(p.itemId());
                buf.writeVarInt(p.count());
            },
            buf -> new RewardReceivedPayload(buf.readIdentifier(), buf.readVarInt())
    );

    @Override
    public CustomPacketPayload.@NonNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
