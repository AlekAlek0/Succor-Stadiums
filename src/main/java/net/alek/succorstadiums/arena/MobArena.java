package net.alek.succorstadiums.arena;

import java.util.ArrayList;
import java.util.List;

public class MobArena {

    public static final String DEFAULT_DIMENSION = "minecraft:overworld";

    private String name;
    private double centerX;
    private double centerY;
    private double centerZ;
    private int width;  // size along the X axis in blocks, centered on centerX
    private int length; // size along the Z axis in blocks, centered on centerZ
    private int radius; // legacy: only present in saves that predate rectangles, converted by migrateLegacySize()
    private int delayBetweenWaves;
    private String group; // null/blank = "Ungrouped"
    private String dimension; // dimension id, e.g. "minecraft:the_nether"; null = Overworld (saves predating this field)
    private List<RewardItem> rewards = new ArrayList<>();
    private List<RewardItem> participationRewards = new ArrayList<>(); // "Good Luck Next Time" reward for players who died but the arena finished
    private final List<Wave> waves = new ArrayList<>();

    public MobArena(String name, double centerX, double centerY, double centerZ, int width, int length, int delayBetweenWaves) {
        this.name = name;
        this.centerX = centerX;
        this.centerY = centerY;
        this.centerZ = centerZ;
        this.width = width;
        this.length = length;
        this.delayBetweenWaves = delayBetweenWaves;
    }

    public String getName() { return name; }
    public double getCenterX() { return centerX; }
    public double getCenterY() { return centerY; }
    public double getCenterZ() { return centerZ; }
    // Full size in blocks. Old circle saves (radius only) read as a square with side = old diameter.
    public int getWidth() { return width > 0 ? width : radius * 2; }
    public int getLength() { return length > 0 ? length : radius * 2; }

    // Converts a circle save to a width/length save. Returns true if anything changed (so the caller can save).
    public boolean migrateLegacySize() {
        if (width > 0 && length > 0 && radius == 0) return false;
        width = getWidth();
        length = getLength();
        radius = 0;
        return true;
    }
    public int getDelayBetweenWaves() { return delayBetweenWaves; }
    public String getGroup() { return group; }

    // Null-guarded: old save data predating this field deserializes with dimension == null via Gson.
    public String getDimension() {
        return (dimension == null || dimension.isBlank()) ? DEFAULT_DIMENSION : dimension;
    }

    public List<Wave> getWaves() { return waves; }
    public int getWaveCount() { return waves.size(); }

    // Null-guarded: old save data predating this field deserializes with rewards == null via Gson.
    public List<RewardItem> getRewards() {
        if (rewards == null) rewards = new ArrayList<>();
        return rewards;
    }
    public void setRewards(List<RewardItem> newRewards) {
        if (rewards == null) rewards = new ArrayList<>();
        rewards.clear();
        if (newRewards != null) rewards.addAll(newRewards);
    }

    public List<RewardItem> getParticipationRewards() {
        if (participationRewards == null) participationRewards = new ArrayList<>();
        return participationRewards;
    }
    public void setParticipationRewards(List<RewardItem> newRewards) {
        if (participationRewards == null) participationRewards = new ArrayList<>();
        participationRewards.clear();
        if (newRewards != null) participationRewards.addAll(newRewards);
    }

    public Wave getWave(int waveNumber) {
        if (waveNumber < 1 || waveNumber > waves.size()) return null;
        return waves.get(waveNumber - 1);
    }

    public void setName(String name) { this.name = name; }
    public void setCenter(double x, double y, double z) { this.centerX = x; this.centerY = y; this.centerZ = z; }
    public void setSize(int width, int length) { this.width = width; this.length = length; this.radius = 0; }
    public void setDelayBetweenWaves(int delay) { this.delayBetweenWaves = delay; }
    public void setGroup(String group) { this.group = (group == null || group.isBlank()) ? null : group; }
    public void setDimension(String dimension) { this.dimension = (dimension == null || dimension.isBlank()) ? null : dimension; }

    public void addWave() {
        waves.add(new Wave(waves.size() + 1));
    }

    public void addWave(String name, Integer delaySeconds) {
        Wave wave = new Wave(waves.size() + 1);
        wave.setName(name);
        wave.setDelaySeconds(delaySeconds);
        waves.add(wave);
    }

    /**
     * Adds a copy of a wave (from the GUI's copy / paste / duplicate).
     *
     * @param position wave number the copy should get (1 = first); 0 or anything past the end adds it last.
     *                 The waves from there on move down one.
     */
    public void addWaveFromPaste(String name, Integer delaySeconds, List<WaveMob> mobs, List<RewardItem> rewards, int position) {
        Wave wave = new Wave(waves.size() + 1);
        wave.setName(name);
        wave.setDelaySeconds(delaySeconds);
        for (WaveMob mob : mobs) {
            wave.addMob(
                    mob.getMobType(), mob.getCount(), mob.getSize(),
                    mob.getRidingMob(), mob.getMainHandItem(), mob.getOffHandItem(),
                    mob.getArmorItems(), mob.getPotionEffects(), mob.getEnchantments()
            );
        }
        wave.setRewards(rewards);
        if (position >= 1 && position <= waves.size()) {
            waves.add(position - 1, wave);
            for (int i = 0; i < waves.size(); i++) waves.get(i).setWaveNumber(i + 1);
        } else {
            waves.add(wave);
        }
    }

    public void removeWave(int waveNumber) {
        if (waveNumber < 1 || waveNumber > waves.size()) return;
        waves.remove(waveNumber - 1);
        for (int i = 0; i < waves.size(); i++) waves.get(i).setWaveNumber(i + 1);
    }

    public void moveWave(int waveNumber, int direction) {
        if (waveNumber < 1 || waveNumber > waves.size()) return;
        int idx = waveNumber - 1;
        int newIdx = idx + direction;
        if (newIdx < 0 || newIdx >= waves.size()) return;
        Wave temp = waves.get(idx);
        waves.set(idx, waves.get(newIdx));
        waves.set(newIdx, temp);
        for (int i = 0; i < waves.size(); i++) waves.get(i).setWaveNumber(i + 1);
    }

    public void renameWave(int waveNumber, String name) {
        Wave wave = getWave(waveNumber);
        if (wave != null) wave.setName(name);
    }

    public void setWaveDelay(int waveNumber, Integer delaySeconds) {
        Wave wave = getWave(waveNumber);
        if (wave != null) wave.setDelaySeconds(delaySeconds);
    }

    @Override
    public String toString() {
        return "MobArena{name='" + name + "', center=(" + centerX + ", " + centerY + ", " + centerZ + "), size=" + getWidth() + "x" + getLength() + ", delayBetweenWaves=" + delayBetweenWaves + ", dimension=" + getDimension() + ", group=" + group + ", waves=" + waves.size() + "}";
    }
}