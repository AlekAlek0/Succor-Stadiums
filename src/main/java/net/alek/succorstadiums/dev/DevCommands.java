package net.alek.succorstadiums.dev;

import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.component.DataComponents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.commands.Commands;
import net.minecraft.ChatFormatting;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

import java.util.concurrent.ConcurrentHashMap;
import java.util.Collection;
import java.util.UUID;
import java.util.Set;

import net.alek.succorstadiums.mana.ManaHelper;
import net.alek.succorstadiums.mana.ManaData;

// Dev only commands and tools class
public class DevCommands {

    // Initialize message when mana is full
    private static final Component MANA_FULL_MESSAGE =
            Component.translatable("message.succorstadiums.mana_full");

    // Players that currently have the dev infinite mana mode enabled
    private static final Set<UUID> INFINITE_MANA_PLAYERS = ConcurrentHashMap.newKeySet();

    // Players that currently have the dev no cooldown mode enabled
    private static final Set<UUID> NO_COOLDOWN_PLAYERS = ConcurrentHashMap.newKeySet();

    // Builds the "dev" subcommand group so it can be attached to the main succorstadiums command
    public static LiteralArgumentBuilder<CommandSourceStack> buildDevCommands() {
        return Commands.literal("dev")
                .then(Commands.literal("disenchant")
                        .executes(DevCommands::executeDisenchant)
                )
                .then(Commands.literal("no_cooldown")
                        .executes(DevCommands::executeToggleNoCooldown)
                )
                .then(Commands.literal("infinite_mana")
                        .executes(DevCommands::executeToggleInfiniteMana)
                )
                // Mana and hypermana commands
                .then(buildManaCommand())
                .then(buildHypermanaCommand());
    }

    // Builds the mana command, used under dev (/succorstadiums dev mana)
    private static LiteralArgumentBuilder<CommandSourceStack> buildManaCommand() {
        return Commands.literal("mana")
                .then(Commands.literal("add")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("amount", IntegerArgument.integer(0))
                                        .executes(DevCommands::executeAddMana)
                                )
                        )
                )
                .then(Commands.literal("consume")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("amount", IntegerArgument.integer(0))
                                        .executes(DevCommands::executeConsumeMana)
                                )
                        )
                );
    }

    // Builds the hypermana command, used under dev (/succorstadiums dev hypermana)
    private static LiteralArgumentBuilder<CommandSourceStack> buildHypermanaCommand() {
        return Commands.literal("hypermana")
                .then(Commands.literal("add")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("amount", IntegerArgument.integer(0))
                                        .executes(DevCommands::executeAddHypermana)
                                )
                        )
                )
                .then(Commands.literal("consume")
                        .then(Commands.argument("targets", EntityArgument.players())
                                .then(Commands.argument("amount", IntegerArgument.integer(0))
                                        .executes(DevCommands::executeConsumeHypermana)
                                )
                        )
                );
    }

    // Registers the tick handler used by the dev tools
    public static void registerDevTick() {

        // Every tick clear the cooldowns of the held items for players with no cooldown mode on
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (NO_COOLDOWN_PLAYERS.isEmpty()) return;

            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (!NO_COOLDOWN_PLAYERS.contains(player.getUUID())) continue;

                for (InteractionHand hand : InteractionHand.values()) {
                    ItemStack held = player.getItemInHand(hand);
                    if (held.isEmpty()) continue;

                    var cooldowns = player.getCooldowns();
                    if (cooldowns.isOnCooldown(held)) {
                        cooldowns.removeCooldown(cooldowns.getCooldownGroup(held));
                    }
                }
            }
        });

        // Every tick refill the mana of players with infinite mana mode on
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (INFINITE_MANA_PLAYERS.isEmpty()) return;

            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (!INFINITE_MANA_PLAYERS.contains(player.getUUID())) continue;

                ManaData data = ManaHelper.get(player);
                int missing = ManaHelper.getMaxMana(player) - data.getMana();
                if (missing > 0) {
                    ManaHelper.addMana(player, missing);
                }
            }
        });
    }

    // Helper method for the dev disenchant command
    private static int executeDisenchant(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();

        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("Only players can use this command."));
            return 0;
        }

        ItemStack stack = player.getItemInHand(InteractionHand.MAIN_HAND);

        if (stack.isEmpty()) {
            source.sendFailure(Component.literal("You're not holding an item."));
            return 0;
        }

        stack.set(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);

        source.sendSuccess(() -> Component.literal("Disenchanted your item."), true);
        return 1;
    }

    // Helper method for the dev no_cooldown command, toggles no item cooldowns for the player
    private static int executeToggleNoCooldown(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();

        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("Only players can use this command."));
            return 0;
        }

        UUID id = player.getUUID();
        boolean enabled = !NO_COOLDOWN_PLAYERS.remove(id);

        if (enabled) {
            NO_COOLDOWN_PLAYERS.add(id);
        }

        Component message = Component.literal("Item Cooldowns: ").withStyle(ChatFormatting.LIGHT_PURPLE)
                .append(Component.literal(enabled ? "ON" : "OFF")
                        .withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED));

        source.sendSuccess(() -> message, true);
        return 1;
    }

    // Helper method for the dev infinite_mana command, toggles infinite mana for the player
    private static int executeToggleInfiniteMana(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();

        if (!(source.getEntity() instanceof ServerPlayer player)) {
            source.sendFailure(Component.literal("Only players can use this command."));
            return 0;
        }

        UUID id = player.getUUID();
        boolean enabled = !INFINITE_MANA_PLAYERS.remove(id);

        if (enabled) {
            INFINITE_MANA_PLAYERS.add(id);
        }

        Component message = Component.literal("Infinite Mana: ").withStyle(ChatFormatting.LIGHT_PURPLE)
                .append(Component.literal(enabled ? "ON" : "OFF")
                        .withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED));

        source.sendSuccess(() -> message, true);
        return 1;
    }

    // Helper method for the mana add command. Returns how many players got mana
    private static int executeAddMana(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        int amount = IntegerArgument.getInteger(ctx, "amount");
        int changed = 0;

        for (ServerPlayer target : EntityArgument.getPlayers(ctx, "targets")) {

            // Tell a target whose mana is already full, then move on to the next one
            if (ManaHelper.get(target).getMana() >= ManaHelper.getMaxMana(target)) {
                target.level().playSound(null, target, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.UI, 1.0f, 0.7f);
                target.sendOverlayMessage(MANA_FULL_MESSAGE);
                continue;
            }

            ManaHelper.addMana(target, amount);
            changed++;
        }

        return changed;
    }

    // Helper method for the mana consume command. Returns how many players were targeted
    private static int executeConsumeMana(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(ctx, "targets");
        int amount = IntegerArgument.getInteger(ctx, "amount");

        for (ServerPlayer target : targets) {
            ManaHelper.consumeManaOnlyClamped(target, amount);
        }

        return targets.size();
    }

    // Helper method for the hypermana add command. Returns how many players were targeted
    private static int executeAddHypermana(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(ctx, "targets");
        int amount = IntegerArgument.getInteger(ctx, "amount");

        for (ServerPlayer target : targets) {
            ManaHelper.addHypermana(target, amount);
        }

        return targets.size();
    }

    // Helper method for the hypermana consume command. Returns how many players were targeted
    private static int executeConsumeHypermana(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        Collection<ServerPlayer> targets = EntityArgument.getPlayers(ctx, "targets");
        int amount = IntegerArgument.getInteger(ctx, "amount");

        for (ServerPlayer target : targets) {
            ManaHelper.consumeHypermanaClamped(target, amount);
        }

        return targets.size();
    }
}