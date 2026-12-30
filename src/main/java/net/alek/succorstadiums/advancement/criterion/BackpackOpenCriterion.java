package net.alek.succorstadiums.advancement.criterion;

import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.advancements.triggers.SimpleCriterionTrigger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.Holder;

import com.mojang.serialization.Codec;

import org.jspecify.annotations.NonNull;

import java.util.Optional;

// BackpackOpenCriterion class
public class BackpackOpenCriterion extends SimpleCriterionTrigger<BackpackOpenCriterion.Conditions> {

    @Override
    public @NonNull Codec<Conditions> codec() {
        return Conditions.CODEC;
    }

    public void trigger(ServerPlayer player) {
        trigger(player, Conditions::requirementsMet);
    }

    public record Conditions(Optional<Holder<LootItemCondition>> playerPredicate) implements SimpleCriterionTrigger.SimpleInstance {
        public static final Codec<BackpackOpenCriterion.Conditions> CODEC = LootItemCondition.CODEC.optionalFieldOf("player")
                .xmap(Conditions::new, Conditions::player).codec();

        @Override
        public Optional<Holder<LootItemCondition>> player() {
            return this.playerPredicate;
        }

        public boolean requirementsMet() {
            return true;
        }
    }
}