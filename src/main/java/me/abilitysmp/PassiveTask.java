package me.abilitysmp;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Runs every tick and keeps passive abilities active. */
public final class PassiveTask extends BukkitRunnable {
    private final AbilitySMP plugin;
    private final MainAbilities mains;
    private final EnchantBoosts boosts;
    private final Map<UUID, Double> chargeProgress = new HashMap<>();
    private long tick;

    public PassiveTask(AbilitySMP plugin, MainAbilities mains, EnchantBoosts boosts) {
        this.plugin = plugin;
        this.mains = mains;
        this.boosts = boosts;
    }

    @Override
    public void run() {
        tick++;
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.isDead()) continue;
            if (tick % 10 == 0) boosts.update(player);
            Held held = plugin.manager().get(player);
            if (held == null) continue;
            if (held.ability() == Ability.SPEED) fasterCharge(player, held.first() ? 2.0 : 1.75);
            if (held.ability() == Ability.FIRE) lavaSwim(player);
            if (tick % 10 == 0) passives(player, held);
        }
    }

    private void passives(Player player, Held held) {
        boolean first = held.first();
        AbilityManager manager = plugin.manager();
        switch (held.ability()) {
            case STRENGTH -> permanent(player, PotionEffectType.STRENGTH, 1);
            case SPEED -> permanent(player, PotionEffectType.SPEED, 1);
            case HEART -> manager.modifier(player, Attribute.MAX_HEALTH, "heart_bonus", first ? 10 : 8,
                    AttributeModifier.Operation.ADD_NUMBER);
            case LUXURY -> permanent(player, PotionEffectType.LUCK, 9);
            case FIRE -> {
                if (!mains.isBurning(player)) permanent(player, PotionEffectType.FIRE_RESISTANCE, 0);
                boolean nether = first && player.getWorld().getEnvironment() == World.Environment.NETHER;
                manager.modifier(player, Attribute.MAX_HEALTH, "nether_bonus", nether ? 6 : 0,
                        AttributeModifier.Operation.ADD_NUMBER);
            }
            case OCEAN -> {
                permanent(player, PotionEffectType.WATER_BREATHING, 0);
                boolean water = player.isInWater();
                if (water) {
                    int amplifier = first ? 1 : 0;
                    player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 30, amplifier, true, false));
                    player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 30, amplifier, true, false));
                }
                manager.modifier(player, Attribute.WATER_MOVEMENT_EFFICIENCY, "ocean_swim",
                        first ? 0.5 : 0.35, AttributeModifier.Operation.ADD_NUMBER);
            }
            case INVISIBILITY -> permanent(player, PotionEffectType.INVISIBILITY, 0);
            case WIND -> permanent(player, PotionEffectType.WEAVING, 0);
            default -> {
            }
        }
    }

    private void permanent(Player player, PotionEffectType type, int amplifier) {
        PotionEffect current = player.getPotionEffect(type);
        if (current != null && current.isInfinite() && current.getAmplifier() >= amplifier) return;
        player.addPotionEffect(new PotionEffect(type, PotionEffect.INFINITE_DURATION, amplifier, true, false, true));
    }

    /** Counts down bow, crossbow and trident use faster than normal. */
    private void fasterCharge(Player player, double multiplier) {
        Material type = player.hasActiveItem() ? player.getActiveItem().getType() : null;
        if (type != Material.BOW && type != Material.CROSSBOW && type != Material.TRIDENT) {
            chargeProgress.remove(player.getUniqueId());
            return;
        }
        double progress = chargeProgress.getOrDefault(player.getUniqueId(), 0.0) + multiplier - 1.0;
        int extra = (int) progress;
        chargeProgress.put(player.getUniqueId(), progress - extra);
        int remaining = player.getActiveItemRemainingTime();
        if (extra > 0 && remaining > extra) player.setActiveItemRemainingTime(remaining - extra);
    }

    private void lavaSwim(Player player) {
        if (!player.isInLava() || player.isFlying() || !player.getCurrentInput().isForward()) return;
        Vector velocity = player.getLocation().getDirection().multiply(0.13);
        if (player.getCurrentInput().isJump()) velocity.setY(0.15);
        player.setVelocity(velocity);
    }
}
