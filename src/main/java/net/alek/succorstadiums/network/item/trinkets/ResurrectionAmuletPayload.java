package net.alek.succorstadiums.network.item.trinkets;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import io.netty.buffer.ByteBuf;

import org.jspecify.annotations.NonNull;

import net.alek.succorstadiums.SuccorStadiums;

public record ResurrectionAmuletPayload(int entityId) implements CustomPacketPayload {

    public static final Type<ResurrectionAmuletPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "sands_of_time")
    );
    public static final StreamCodec<ByteBuf, ResurrectionAmuletPayload> CODEC =
            StreamCodec.composite(ByteBufCodecs.INT, ResurrectionAmuletPayload::entityId, ResurrectionAmuletPayload::new);

    @Override
    public @NonNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}