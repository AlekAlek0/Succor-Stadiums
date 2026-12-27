package net.alek.succorstadiums.mana;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.serialization.Codec;

// ManaData class
public final class ManaData {
    private static final int DEFAULT_MAX_MANA = 10;

    private static final int REGEN_DELAY_TICKS = 40;
    private static final int REGEN_DELAY_TICKS_SICK = 60;
    private static final int REGEN_INTERVAL_TICKS = 10;
    private static final int REGEN_INTERVAL_TICKS_SICK = 20;
    private static final int REGEN_AMOUNT = 1;

    public static final Codec<ManaData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                    Codec.INT.fieldOf("mana").forGetter(ManaData::getMana),
                    Codec.INT.fieldOf("ticksSinceLastUse").forGetter(ManaData::getTicksSinceLastUse),
                    Codec.INT.fieldOf("regenTickCounter").forGetter(ManaData::getRegenTickCounter)
            ).apply(instance, ManaData::new)
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, ManaData> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.VAR_INT, ManaData::getMana,
                    ByteBufCodecs.VAR_INT, ManaData::getTicksSinceLastUse,
                    ByteBufCodecs.VAR_INT, ManaData::getRegenTickCounter,
                    ManaData::new
            );

    private final int mana;
    private final int ticksSinceLastUse;
    private final int regenTickCounter;

    public ManaData() {
        this(DEFAULT_MAX_MANA, REGEN_DELAY_TICKS, 0);
    }

    public ManaData(int mana, int ticksSinceLastUse, int regenTickCounter) {
        this.mana = Math.max(0, mana);
        this.ticksSinceLastUse = ticksSinceLastUse;
        this.regenTickCounter = regenTickCounter;
    }

    public int getMana() {
        return this.mana;
    }

    public int getTicksSinceLastUse() {
        return this.ticksSinceLastUse;
    }

    public int getRegenTickCounter() {
        return this.regenTickCounter;
    }

    public ManaData withManaConsumed(int amount) {
        if (this.mana < amount) {
            return this;
        }
        return new ManaData(this.mana - amount, 0, 0);
    }

    public ManaData withManaAdded(int amount, int maxMana) {
        int newMana = Math.min(this.mana + amount, maxMana);
        if (newMana == this.mana) {
            return this;
        }
        return new ManaData(newMana, this.ticksSinceLastUse, this.regenTickCounter);
    }

    public ManaData withManaConsumedClamped(int amount) {
        int newMana = Math.max(0, this.mana - amount);
        if (newMana == this.mana) {
            return this;
        }
        return new ManaData(newMana, 0, 0);
    }

    /**
     * Lowers mana to the max if the max attribute dropped below the current mana.
     */
    public ManaData withManaCappedTo(int maxMana) {
        if (this.mana <= maxMana) {
            return this;
        }
        return new ManaData(maxMana, this.ticksSinceLastUse, this.regenTickCounter);
    }

    public boolean hasEnoughMana(int amount) {
        return this.mana >= amount;
    }

    /**
     * @param sick whether Mana Sickness is active: delay 40->60 ticks, interval 10->20 ticks
     * @param regenerating whether Mana Regeneration is active: uses hypermana's delay, interval and amount,
     *                     and takes priority over Mana Sickness
     */
    public ManaData ticked(boolean sick, boolean regenerating, int maxMana) {
        if (this.mana >= maxMana) {
            return this;
        }

        int delay = sick ? REGEN_DELAY_TICKS_SICK : REGEN_DELAY_TICKS;
        int interval = sick ? REGEN_INTERVAL_TICKS_SICK : REGEN_INTERVAL_TICKS;
        int amount = REGEN_AMOUNT;

        if (regenerating) {
            delay = HypermanaData.REGEN_DELAY_TICKS;
            interval = HypermanaData.REGEN_INTERVAL_TICKS;
            amount = HypermanaData.REGEN_AMOUNT;
        }

        if (this.ticksSinceLastUse < delay) {
            return new ManaData(this.mana, this.ticksSinceLastUse + 1, this.regenTickCounter);
        }

        int newCounter = this.regenTickCounter + 1;
        if (newCounter >= interval) {
            int newMana = Math.min(this.mana + amount, maxMana);
            return new ManaData(newMana, this.ticksSinceLastUse, 0);
        }

        return new ManaData(this.mana, this.ticksSinceLastUse, newCounter);
    }
}