package net.alek.succorstadiums.arena;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.UUID;
import java.util.Map;

public class ArenaSessionManager {

    private static final Map<String, ArenaSession> activeSessions = new HashMap<>();

    // Rewards waiting for a player who was dead or offline when they were earned, by player UUID.
    // Kept in memory only, so they are lost if the server restarts before the player respawns or joins.
    private static final Map<UUID, List<RewardItem>> heldRewards = new HashMap<>();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(ArenaSessionManager::tick);
        ServerLivingEntityEvents.AFTER_DEATH.register(ArenaSessionManager::onLivingEntityDeath);
        // newPlayer is the fresh ServerPlayer Minecraft makes on respawn; the old one is thrown away
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> giveHeldRewards(newPlayer));
        ServerPlayerEvents.JOIN.register(ArenaSessionManager::giveHeldRewards);
    }

    public static ArenaSession getSession(String arenaName) {
        return activeSessions.get(arenaName);
    }

    public static void startSession(ArenaSession session) {
        String arenaName = session.getArena().getName();
        if (activeSessions.containsKey(arenaName)) return;
        activeSessions.put(arenaName, session);
        session.start();
    }

    public static void stopSession(String arenaName) {
        activeSessions.remove(arenaName);
    }

    public static boolean isRunning(String arenaName) {
        return activeSessions.containsKey(arenaName);
    }

    // Keeps rewards for a player who can't receive them right now (dead or offline)
    static void holdRewards(UUID playerUUID, List<RewardItem> rewards) {
        heldRewards.computeIfAbsent(playerUUID, uuid -> new ArrayList<>()).addAll(rewards);
    }

    // Gives a player any rewards held for them, once they are alive (after respawning or joining)
    private static void giveHeldRewards(ServerPlayer player) {
        // Someone who logged out on the death screen joins still dead: wait for their respawn
        if (!player.isAlive()) return;
        List<RewardItem> rewards = heldRewards.remove(player.getUUID());
        if (rewards == null || rewards.isEmpty()) return;
        ArenaSession.giveRewards(player, rewards, message -> player.sendSystemMessage(Component.literal(message)));
        player.sendSystemMessage(Component.literal("§aYou received your arena participation rewards."));
    }

    private static void tick(MinecraftServer server) {
        List<String> toRemove = new ArrayList<>();

        // Loop over a copy: an arena that ends during its tick removes itself from activeSessions,
        // and changing a map while looping over it can crash the game
        for (Map.Entry<String, ArenaSession> entry : new ArrayList<>(activeSessions.entrySet())) {
            entry.getValue().tick();
            if (entry.getValue().isFinished()) {
                toRemove.add(entry.getKey());
            }
        }
        toRemove.forEach(activeSessions::remove);
    }

    // Handle living entity death event
    private static void onLivingEntityDeath(LivingEntity entity, DamageSource damageSource) {
        if (entity instanceof ServerPlayer player) {
            UUID playerUUID = player.getUUID();
            for (ArenaSession session : activeSessions.values()) {
                if (session.hasPlayer(playerUUID)) {
                    session.onPlayerDeath(player);
                    break;
                }
            }
        }
    }
}
