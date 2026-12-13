package net.alek.succorstadiums.arena;

import java.util.ArrayList;
import java.util.List;

// Wave class
public class Wave {

    // Variables to track wave number, optional name, optional delay override, and list of wave mobs
    private int waveNumber;
    private String name;
    private Integer delaySeconds;
    private final List<WaveMob> mobs;
    private List<RewardItem> rewards = new ArrayList<>();

    // Constructor to create a wave
    public Wave(int waveNumber) {
        this.waveNumber = waveNumber;
        this.mobs = new ArrayList<>();
    }

    // Accessor method to get the wave number
    public int getWaveNumber() { return waveNumber; }

    // Mutator method to set the wave number
    public void setWaveNumber(int waveNumber) { this.waveNumber = waveNumber; }

    // Accessor method to get the wave's custom name
    public String getName() { return name; }

    // Mutator method to set the wave's custom name
    public void setName(String name) { this.name = (name == null || name.isBlank()) ? null : name; }

    // Accessor method to get this wave's raw delay override (maybe null)
    public Integer getDelaySeconds() { return delaySeconds; }

    // Mutator method to set this wave's delay override (null clears it, falling back to the arena default)
    public void setDelaySeconds(Integer delaySeconds) { this.delaySeconds = delaySeconds; }

    // Resolves this wave's effective delay: its own override if set, otherwise the arena's default
    public int getEffectiveDelay(int arenaDefaultDelay) {
        return delaySeconds != null ? delaySeconds : arenaDefaultDelay;
    }

    // Accessor method to get the mobs in a wave
    public List<WaveMob> getMobs() { return mobs; }

    // Mutator method to add a mob to a wave
    public void addMob(String mobType, int count, Integer size, String ridingMob,
                       String mainHandItem, String offHandItem, List<String> armorItems,
                       String potionEffects, String enchantments) {

        // Check if a mob with the same type matching passed arguments already exist
        // in the wave by using the WaveMob matches method
        WaveMob existingMob = mobs.stream()
                .filter(mob -> mob.matches(
                        mobType,
                        size,
                        ridingMob,
                        mainHandItem,
                        offHandItem,
                        armorItems,
                        potionEffects,
                        enchantments
                ))
                .findFirst()
                .orElse(null);

        // Check if mob already exists if so add to existing if not create new mob in wave
        if (existingMob != null) {
            existingMob.setCount(existingMob.getCount() + count);
        } else {
            mobs.add(new WaveMob(mobType, count, size, ridingMob, mainHandItem, offHandItem,
                    armorItems, potionEffects, enchantments));
        }
    }

    // Mutator method to remove a mob from a wave
    public void removeMob(String mobType, int count, Integer size, String ridingMob,
                          String mainHandItem, String offHandItem, List<String> armorItems,
                          String potionEffects, String enchantments) {

        // For each wave mob in the wave mobs list if mob matches then
        for (WaveMob mob : mobs) {
            if (mob.matches(mobType, size, ridingMob,
                    mainHandItem, offHandItem, armorItems,
                    potionEffects, enchantments
            )) {

                // Get the available mobs, the count to remove and the new count after we remove
                int available = mob.getCount();
                int toRemove = count == -1 ? available : Math.min(count, available);
                int newCount = available - toRemove;

                // If the new count is greater than or equal to 0 remove mob from wave mob list
                if (newCount <= 0) {
                    mobs.remove(mob);
                } else {
                    // Else set the mob count in the list to the new count
                    mob.setCount(newCount);
                }
                return;
            }
        }
    }

    // Mutator method to replace every mob in a wave (Save Wave in the arena GUI).
    // Goes through addMob so identical mobs still merge into one entry, like they always have.
    public void setMobs(List<WaveMob> newMobs) {
        mobs.clear();
        for (WaveMob m : newMobs) {
            if (m.getCount() <= 0) continue;
            addMob(m.getMobType(), m.getCount(), m.getSize(), m.getRidingMob(),
                    m.getMainHandItem(), m.getOffHandItem(), m.getArmorItems(),
                    m.getPotionEffects(), m.getEnchantments());
        }
    }

    // Accessor method to get total mob count in a wave
    public int getTotalMobCount() {
        return mobs.stream().mapToInt(WaveMob::getCount).sum();
    }

    // Accessor method to get rewards in a wave
    public List<RewardItem> getRewards() {
        if (rewards == null) rewards = new ArrayList<>();
        return rewards;
    }

    // Mutator method to set rewards in a wave
    public void setRewards(List<RewardItem> newRewards) {
        if (rewards == null) rewards = new ArrayList<>();
        rewards.clear();
        if (newRewards != null) rewards.addAll(newRewards);
    }

}