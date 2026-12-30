package net.alek.succorstadiums.network.arena;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;

import io.netty.buffer.ByteBuf;

import org.jspecify.annotations.NonNull;

import java.util.List;

import net.alek.succorstadiums.SuccorStadiums;

// The message that the client sends to the server to create, edit, start or stop arenas and to
// add, remove or reorder their waves. Saving a wave's mobs and rewards has its own packets
// (ArenaSaveWavePayload, ArenaSetRewardsPayload, ArenaPasteWavePayload).
public record ArenaActionPayload(Action action, String arenaName, String newName,
                                 int waveNumber,
                                 double x, double y, double z,
                                 int width, int length, int delay,
                                 List<String> playerNames) implements CustomPacketPayload {

    // Enum listing every action the arena payload can request
    public enum Action {
        REQUEST_DATA,
        SET_ARENA_GROUP, CREATE_ARENA,
        REMOVE_ARENA, EDIT_ARENA,
        REMOVE_WAVE,
        MOVE_WAVE_UP, MOVE_WAVE_DOWN,
        ADD_WAVE_FULL,
        START_ARENA, STOP_ARENA,
        REORDER_ARENAS
    }

    // Create the packet type for the arena action payload identified as succorstadiums:arena_action
    public static final CustomPacketPayload.Type<ArenaActionPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(SuccorStadiums.MOD_ID, "arena_action"));

    // Writes and reads a list of text, used for the player names
    private static final StreamCodec<ByteBuf, List<String>> STRING_LIST =
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list());

    // Defines how to write the payload to bytes and read it back; both halves must use the same field order
    public static final StreamCodec<FriendlyByteBuf, ArenaActionPayload> CODEC = StreamCodec.of(
            (buf, p) -> {

                // Write the data related to action, arena, wave, position, size, delay and players to the packet
                buf.writeEnum(p.action());
                buf.writeUtf(p.arenaName());
                buf.writeUtf(p.newName());
                buf.writeInt(p.waveNumber());
                buf.writeDouble(p.x());
                buf.writeDouble(p.y());
                buf.writeDouble(p.z());
                buf.writeInt(p.width());
                buf.writeInt(p.length());
                buf.writeInt(p.delay());
                STRING_LIST.encode(buf, p.playerNames());
            },

            // Read the fields back in the same order they were written
            buf -> {
                Action action = buf.readEnum(Action.class);
                String arenaName = buf.readUtf();
                String newName = buf.readUtf();
                int waveNumber = buf.readInt();
                double x = buf.readDouble();
                double y = buf.readDouble();
                double z = buf.readDouble();
                int width = buf.readInt();
                int length = buf.readInt();
                int delay = buf.readInt();
                List<String> playerNames = STRING_LIST.decode(buf);

                // Return the new ArenaActionPayload
                return new ArenaActionPayload(action, arenaName, newName, waveNumber, x, y, z, width, length, delay, playerNames);
            }
    );

    // Override the type which tells minecraft which identifier to attach when this payload is sent
    @Override
    public CustomPacketPayload.@NonNull Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    // Shortcuts for building the payload; fields an action doesn't need are filled with empty values
    public static ArenaActionPayload requestData() {
        return new ArenaActionPayload(Action.REQUEST_DATA, "", "", 0, 0, 0, 0, 0, 0, 0, List.of());
    }
    public static ArenaActionPayload setArenaGroup(String arenaName, String groupName) {
        return new ArenaActionPayload(Action.SET_ARENA_GROUP, arenaName, groupName, 0, 0, 0, 0, 0, 0, 0, List.of());
    }
    public static ArenaActionPayload createArena(String name, double x, double y, double z, int width, int length, int delay) {
        return new ArenaActionPayload(Action.CREATE_ARENA, name, "", 0, x, y, z, width, length, delay, List.of());
    }
    public static ArenaActionPayload removeArena(String name) {
        return new ArenaActionPayload(Action.REMOVE_ARENA, name, "", 0, 0, 0, 0, 0, 0, 0, List.of());
    }
    public static ArenaActionPayload editArena(String name, String newName, double x, double y, double z, int width, int length, int delay) {
        return new ArenaActionPayload(Action.EDIT_ARENA, name, newName, 0, x, y, z, width, length, delay, List.of());
    }
    public static ArenaActionPayload addWaveFull(String arenaName, String name, int delaySeconds) {
        return new ArenaActionPayload(Action.ADD_WAVE_FULL, arenaName, name, 0, 0, 0, 0, 0, 0, delaySeconds, List.of());
    }
    public static ArenaActionPayload removeWave(String arena, int wave) {
        return new ArenaActionPayload(Action.REMOVE_WAVE, arena, "", wave, 0, 0, 0, 0, 0, 0, List.of());
    }
    public static ArenaActionPayload moveWaveUp(String arenaName, int waveNumber) {
        return new ArenaActionPayload(Action.MOVE_WAVE_UP, arenaName, "", waveNumber, 0, 0, 0, 0, 0, 0, List.of());
    }
    public static ArenaActionPayload moveWaveDown(String arenaName, int waveNumber) {
        return new ArenaActionPayload(Action.MOVE_WAVE_DOWN, arenaName, "", waveNumber, 0, 0, 0, 0, 0, 0, List.of());
    }
    public static ArenaActionPayload startArena(String arena, List<String> playerNames) {
        return new ArenaActionPayload(Action.START_ARENA, arena, "", 0, 0, 0, 0, 0, 0, 0, playerNames);
    }
    /** Every arena name in the new sidebar order (carried in the playerNames list). */
    public static ArenaActionPayload reorderArenas(List<String> arenaNames) {
        return new ArenaActionPayload(Action.REORDER_ARENAS, "", "", 0, 0, 0, 0, 0, 0, 0, arenaNames);
    }
    /** The same, also moving one arena into another group ("" = no group) in the same step. */
    public static ArenaActionPayload reorderArenas(List<String> arenaNames, String movedArena, String newGroup) {
        return new ArenaActionPayload(Action.REORDER_ARENAS, movedArena, newGroup, 0, 0, 0, 0, 0, 0, 0, arenaNames);
    }
    public static ArenaActionPayload stopArena(String arena) {
        return new ArenaActionPayload(Action.STOP_ARENA, arena, "", 0, 0, 0, 0, 0, 0, 0, List.of());
    }
}
