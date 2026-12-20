package net.alek.succorstadiums.network.item.armor;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import io.netty.buffer.ByteBuf;

import org.jspecify.annotations.NonNull;

import net.alek.succorstadiums.SuccorStadiums;

public record ArachnoDoubleJumpResultPayload(boolean success) implements CustomPacketPayload {
    public static final Type<ArachnoDoubleJumpResultPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "arachno_double_jump_result"));

    public static final StreamCodec<ByteBuf, ArachnoDoubleJumpResultPayload> CODEC =
            StreamCodec.of(
                    (buf, payload) -> buf.writeBoolean(payload.success()),
                    buf -> new ArachnoDoubleJumpResultPayload(buf.readBoolean())
            );

    @Override
    public @NonNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}