package net.alek.succorstadiums.network.item.armor;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import io.netty.buffer.ByteBuf;

import org.jspecify.annotations.NonNull;

import net.alek.succorstadiums.SuccorStadiums;

public record ArachnoDoubleJumpPayload() implements CustomPacketPayload {
    public static final Type<ArachnoDoubleJumpPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "arachno_double_jump"));

    public static final StreamCodec<ByteBuf, ArachnoDoubleJumpPayload> CODEC =
            StreamCodec.of((buf, payload) -> {}, buf -> new ArachnoDoubleJumpPayload());

    @Override
    public @NonNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
