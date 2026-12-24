package net.alek.succorstadiums.network.item.weapons.ranged;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import io.netty.buffer.ByteBuf;

import org.jspecify.annotations.NonNull;

import net.alek.succorstadiums.SuccorStadiums;

// Sent from the client when the player left clicks while drawing the Arachno-Arcana Crossbow
public record ArachnoArcanaReloadPayload() implements CustomPacketPayload {
    public static final Type<ArachnoArcanaReloadPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "arachno_arcana_reload"));

    public static final StreamCodec<ByteBuf, ArachnoArcanaReloadPayload> CODEC =
            StreamCodec.of((buf, payload) -> {}, buf -> new ArachnoArcanaReloadPayload());

    @Override
    public @NonNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
