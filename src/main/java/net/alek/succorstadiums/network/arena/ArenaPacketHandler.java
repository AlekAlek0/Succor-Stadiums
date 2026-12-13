package net.alek.succorstadiums.network.arena;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.network.chat.Component;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

import java.util.ArrayList;
import java.util.List;

import net.alek.succorstadiums.arena.*;

// ArenaPacketHandler class
public class ArenaPacketHandler {

    private static final org.slf4j.Logger LOGGER = org.slf4j.LoggerFactory.getLogger("SuccorStadiums/Packets");

    public static void register() {

        ServerPlayNetworking.registerGlobalReceiver(ArenaActionPayload.TYPE, (payload, context) -> context.server().execute(() -> {
            ServerPlayer player = context.player();
            handle(payload, player, context.server());
        }));

        ServerPlayNetworking.registerGlobalReceiver(OpenMobArenaRequestPayload.TYPE, (payload, context) -> context.server().execute(() -> {

            ServerPlayer player = context.player();

            ServerPlayNetworking.send(
                    player,
                    new OpenMobArenaPayload()
            );

            // Advancement IDs for the reward screen's autofill; sent once per GUI open
            ServerPlayNetworking.send(
                    player,
                    AdvancementListPayload.fromServer(context.server())
            );

            // Mob loadout presets for the Add Mob form; sent again after every preset change
            ServerPlayNetworking.send(player, MobPresetsPayload.fromServer());

        }));

        // Save or delete a mob loadout preset from the Add Mob form, then send the new list back
        ServerPlayNetworking.registerGlobalReceiver(MobPresetActionPayload.TYPE, (payload, context) -> context.server().execute(() -> {
            ServerPlayer player = context.player();
            MobPresetsPayload.PresetEntry p = payload.preset();
            String name = p.name().trim();
            if (!name.isEmpty() && name.length() <= MobPresetManager.MAX_NAME_LENGTH) {
                if (payload.delete()) {
                    MobPresetManager.remove(name);
                } else if (!MobPresetManager.put(new MobPreset(name, p.mainHandItem().trim(), p.offHandItem().trim(),
                        p.armorItems().stream().map(String::trim).toList(), p.potionEffects(), p.enchantments()))) {
                    player.sendSystemMessage(Component.literal("§cThis world already has "
                            + MobPresetManager.MAX_PRESETS + " mob presets. Delete one to save a new one."));
                }
            }
            ServerPlayNetworking.send(player, MobPresetsPayload.fromServer());
        }));

        ServerPlayNetworking.registerGlobalReceiver(ArenaPasteWavePayload.TYPE, (payload, context) -> context.server().execute(() -> {
            ServerPlayer player = context.player();
            MobArena arena = MobArenaManager.getArena(payload.targetArenaName());
            if (arena != null) {
                List<WaveMob> mobs = new ArrayList<>();
                for (ArenaDataPayload.MobEntry m : payload.mobs()) {
                    mobs.add(new WaveMob(
                            m.mobType(), m.count(), m.size(), m.ridingMob(),
                            m.mainHandItem(), m.offHandItem(), m.armorItems(),
                            m.potionEffects(), m.enchantments()
                    ));
                }
                List<RewardItem> rewards = new ArrayList<>();
                for (ArenaDataPayload.RewardEntry r : payload.rewards()) {
                    rewards.add(r.isAdvancement() ? RewardItem.ofAdvancement(r.advancementId())
                            : new RewardItem(r.itemId(), r.count(), r.xp(), r.levels()));
                }
                Integer delay = payload.delaySeconds() < 0 ? null : payload.delaySeconds();
                arena.addWaveFromPaste(payload.waveName(), delay, mobs, rewards, payload.position());
                MobArenaManager.save();
            }
            sendData(player);
        }));

        // Save Wave from the wave editor: replace the wave's name, delay, mobs and rewards in one go
        ServerPlayNetworking.registerGlobalReceiver(ArenaSaveWavePayload.TYPE, (payload, context) -> context.server().execute(() -> {
            ServerPlayer player = context.player();
            MobArena arena = MobArenaManager.getArena(payload.arenaName());
            Wave wave = arena == null ? null : arena.getWave(payload.waveNumber());
            if (wave != null) {
                List<WaveMob> mobs = new ArrayList<>();
                for (ArenaDataPayload.MobEntry m : payload.mobs()) {
                    mobs.add(new WaveMob(
                            m.mobType(), m.count(), m.size(), m.ridingMob(),
                            m.mainHandItem(), m.offHandItem(), m.armorItems(),
                            m.potionEffects(), m.enchantments()
                    ));
                }
                List<RewardItem> rewards = new ArrayList<>();
                for (ArenaDataPayload.RewardEntry r : payload.rewards()) {
                    rewards.add(r.isAdvancement() ? RewardItem.ofAdvancement(r.advancementId())
                            : new RewardItem(r.itemId(), r.count(), r.xp(), r.levels()));
                }
                String name = payload.waveName().trim();
                wave.setName(name.isEmpty() ? null : name);
                wave.setDelaySeconds(payload.delaySeconds() < 0 ? null : payload.delaySeconds());
                wave.setMobs(mobs);
                wave.setRewards(rewards);
                MobArenaManager.save();
            }
            sendData(player);
        }));

        ServerPlayNetworking.registerGlobalReceiver(ArenaSetRewardsPayload.TYPE, (payload, context) -> context.server().execute(() -> {
            ServerPlayer player = context.player();
            MobArena arena = MobArenaManager.getArena(payload.arenaName());
            if (arena != null) {
                List<RewardItem> rewards = new ArrayList<>();
                for (ArenaDataPayload.RewardEntry r : payload.rewards()) {
                    if (r.isAdvancement()) {
                        rewards.add(RewardItem.ofAdvancement(r.advancementId()));
                    } else {
                        rewards.add(new RewardItem(r.itemId(), r.count(), r.xp(), r.levels()));
                    }
                }
                if (payload.participation()) {
                    arena.setParticipationRewards(rewards);
                } else if (payload.waveNumber() <= 0) {
                    arena.setRewards(rewards);
                } else {
                    Wave wave = arena.getWave(payload.waveNumber());
                    if (wave != null) wave.setRewards(rewards);
                }
                MobArenaManager.save();
            }
            sendData(player);
        }));
    }

    private static void handle(ArenaActionPayload p, ServerPlayer player, MinecraftServer server) {

        switch (p.action()) {

            case REQUEST_DATA -> sendData(player);

            case SET_ARENA_GROUP -> {
                MobArena arena = MobArenaManager.getArena(p.arenaName());
                if (arena != null) {
                    arena.setGroup(p.newName());
                    MobArenaManager.save();
                }
                sendData(player);
            }
            case CREATE_ARENA -> {
                MobArenaManager.createArena(p.arenaName(), p.x(), p.y(), p.z(), p.width(), p.length(), p.delay());
                sendData(player);
            }
            case REMOVE_ARENA -> {
                if (ArenaSessionManager.isRunning(p.arenaName())) {
                    ArenaSession session = ArenaSessionManager.getSession(p.arenaName());
                    if (session != null) session.KillCurrentWave();
                    ArenaSessionManager.stopSession(p.arenaName());
                    LOGGER.info("Stopped running arena {} before deletion.", p.arenaName());
                }
                MobArenaManager.removeArena(p.arenaName());
                sendData(player);
            }
            case EDIT_ARENA -> {
                MobArena arena = MobArenaManager.getArena(p.arenaName());
                if (arena != null) {
                    if (!p.newName().isEmpty() && !p.newName().equals(p.arenaName())) {
                        MobArenaManager.renameArena(p.arenaName(), p.newName());
                        arena = MobArenaManager.getArena(p.newName());
                    }
                    if (arena != null) {
                        arena.setCenter(p.x(), p.y(), p.z());
                        arena.setSize(p.width(), p.length());
                        arena.setDelayBetweenWaves(p.delay());
                        MobArenaManager.save();
                    }
                }
                sendData(player);
            }
            case REMOVE_WAVE -> {
                MobArena arena = MobArenaManager.getArena(p.arenaName());
                if (arena != null) { arena.removeWave(p.waveNumber()); MobArenaManager.save(); }
                sendData(player);
            }
            case MOVE_WAVE_UP -> {
                MobArena arena = MobArenaManager.getArena(p.arenaName());
                if (arena != null) {
                    arena.moveWave(p.waveNumber(), -1);
                    MobArenaManager.save();
                }
                sendData(player);
            }
            case MOVE_WAVE_DOWN -> {
                MobArena arena = MobArenaManager.getArena(p.arenaName());
                if (arena != null) {
                    arena.moveWave(p.waveNumber(), 1);
                    MobArenaManager.save();
                }
                sendData(player);
            }
            case ADD_WAVE_FULL -> {
                MobArena arena = MobArenaManager.getArena(p.arenaName());
                if (arena != null) {
                    String name = p.newName().trim();
                    Integer delay = p.delay() < 0 ? null : p.delay();
                    arena.addWave(name.isEmpty() ? null : name, delay);
                    MobArenaManager.save();
                }
                sendData(player);
            }
            case START_ARENA -> {
                MobArena arena = MobArenaManager.getArena(p.arenaName());
                if (arena != null && !ArenaSessionManager.isRunning(p.arenaName())) {
                    List<ServerPlayer> targetPlayers = new ArrayList<>();
                    for (String playerName : p.playerNames()) {
                        ServerPlayer targetPlayer = server.getPlayerList().getPlayerByName(playerName);
                        if (targetPlayer != null) {
                            targetPlayers.add(targetPlayer);
                        } else {
                            LOGGER.warn("Player {} not found for starting arena {}.", playerName, p.arenaName());
                        }
                    }

                    if (!targetPlayers.isEmpty()) {
                        ArenaSession session = new ArenaSession(arena, player.level(), targetPlayers);
                        ArenaSessionManager.startSession(session);
                    } else {
                        LOGGER.warn("No valid players selected to start arena {}.", p.arenaName());
                    }
                }
                sendData(player);
            }
            case STOP_ARENA -> {
                ArenaSession session = ArenaSessionManager.getSession(p.arenaName());
                if (session != null) session.KillCurrentWave();
                ArenaSessionManager.stopSession(p.arenaName());
                sendData(player);
            }
            // Arenas or groups dragged in the sidebar: the packet carries every arena name in the new order.
            // An arena dragged into another group also names that arena and its new group ("" = ungrouped).
            case REORDER_ARENAS -> {
                MobArena moved = p.arenaName().isEmpty() ? null : MobArenaManager.getArena(p.arenaName());
                if (moved != null) moved.setGroup(p.newName());
                MobArenaManager.reorder(p.playerNames());
                sendData(player);
            }
        }
    }

    private static void sendData(ServerPlayer player) {
        ServerPlayNetworking.send(player, ArenaDataPayload.fromServer());
    }
}