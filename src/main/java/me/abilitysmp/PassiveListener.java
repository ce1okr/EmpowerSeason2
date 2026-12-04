package me.abilitysmp;

import io.papermc.paper.event.player.PlayerShieldDisableEvent;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPotionEffectEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.player.PlayerExpChangeEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Passive abilities that react to events. */
public final class PassiveListener implements Listener {
    private final AbilitySMP plugin;
    private final MainAbilities mains;
    private final NamespacedKey bowArrowKey;
    private final Map<UUID, Integer> combos = new HashMap<>();

    public PassiveListener(AbilitySMP plugin, MainAbilities mains) {
        this.plugin = plugin;
        this.mains = mains;
        this.bowArrowKey = new NamespacedKey(plugin, "bow_arrow");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return;
        Player attacker = null;
        boolean melee = event.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK;
        if (event.getDamager() instanceof Player player) {
            attacker = player;
        } else if (event.getDamager() instanceof AbstractArrow arrow && arrow.getShooter() instanceof Player player) {
            attacker = player;
        }
        // Blocked or zero-damage hits do not count
        if (attacker == null || attacker == victim || event.getFinalDamage() <= 0) return;

        mains.rememberTarget(attacker, victim);
        combos.remove(victim.getUniqueId()); // being hit back breaks the combo

        Held held = plugin.manager().get(attacker);
        if (held == null) return;

        if (held.ability() == Ability.STRENGTH && melee) {
            int hits = combos.merge(attacker.getUniqueId(), 1, Integer::sum);
            if (hits > (held.first() ? 3 : 5)) event.setDamage(event.getDamage() * 2);
        }
        if (held.ability() == Ability.REGENERATION) {
            mains.addRegeneration(attacker, held.first() ? 30 : 20);
        }
        if (held.ability() == Ability.INVISIBILITY
                && event.getDamager().getPersistentDataContainer().has(bowArrowKey, PersistentDataType.BYTE)) {
            victim.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, held.first() ? 100 : 60, 0));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent event) {
        if (event.getBow() != null && event.getBow().getType() == Material.BOW) {
            event.getProjectile().getPersistentDataContainer().set(bowArrowKey, PersistentDataType.BYTE, (byte) 1);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onFall(EntityDamageEvent event) {
        if (event.getCause() == EntityDamageEvent.DamageCause.FALL && event.getEntity() instanceof Player player
                && plugin.manager().has(player, Ability.WIND)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onShieldDisable(PlayerShieldDisableEvent event) {
        if (event.getDamager() instanceof Player attacker && plugin.manager().has(attacker, Ability.STRENGTH)
                && attacker.getInventory().getItemInMainHand().getType().name().endsWith("_AXE")) {
            event.setCooldown(200);
        }
        if (plugin.manager().has(event.getPlayer(), Ability.HASTE)) {
            event.setCooldown(event.getCooldown() / 2);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onExp(PlayerExpChangeEvent event) {
        Held held = plugin.manager().get(event.getPlayer());
        if (held == null || held.ability() != Ability.LUXURY || event.getAmount() <= 0) return;
        double multiplier = mains.isLuxuryActive(event.getPlayer()) ? 5 : held.first() ? 3 : 2;
        event.setAmount((int) Math.round(event.getAmount() * multiplier));
    }

    @EventHandler(ignoreCancelled = true)
    public void onEat(PlayerItemConsumeEvent event) {
        Player player = event.getPlayer();
        Held held = plugin.manager().get(player);
        if (held == null) return;
        Material food = event.getItem().getType();

        if (held.ability() == Ability.REGENERATION && food.isEdible() && food != Material.POTION) {
            // 1 saturation bar = 2 points. Applied after the food itself.
            float extra = held.first() ? 6 : 4;
            Bukkit.getScheduler().runTask(plugin, () ->
                    player.setSaturation(Math.min(player.getFoodLevel(), player.getSaturation() + extra)));
        }
        if (held.ability() == Ability.HEART) {
            if (food == Material.GOLDEN_APPLE) absorption(player, 1, 6);
            if (food == Material.ENCHANTED_GOLDEN_APPLE) absorption(player, 4, 20);
        }
    }

    private void absorption(Player player, int amplifier, double points) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            player.removePotionEffect(PotionEffectType.ABSORPTION);
            player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 2400, amplifier));
            player.setAbsorptionAmount(points);
        });
    }

    /** Strength/Speed cap and Luxury's longer potions. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEffect(EntityPotionEffectEvent event) {
        PotionEffect effect = event.getNewEffect();
        if (effect == null || !(event.getEntity() instanceof Player player)) return;

        if (mains.isBurning(player) && effect.getType().equals(PotionEffectType.FIRE_RESISTANCE)) {
            event.setCancelled(true);
            return;
        }

        EntityPotionEffectEvent.Cause cause = event.getCause();
        if (cause == EntityPotionEffectEvent.Cause.PLUGIN || cause == EntityPotionEffectEvent.Cause.COMMAND) return;

        int amplifier = effect.getAmplifier();
        int duration = effect.getDuration();

        if (plugin.getConfig().getBoolean("cap-strength-speed") && amplifier > 0
                && (effect.getType().equals(PotionEffectType.STRENGTH) || effect.getType().equals(PotionEffectType.SPEED))) {
            amplifier = 0;
        }

        boolean fromPotion = cause == EntityPotionEffectEvent.Cause.POTION_DRINK
                || cause == EntityPotionEffectEvent.Cause.POTION_SPLASH
                || cause == EntityPotionEffectEvent.Cause.AREA_EFFECT_CLOUD
                || cause == EntityPotionEffectEvent.Cause.ARROW;
        Held held = plugin.manager().get(player);
        if (fromPotion && held != null && held.ability() == Ability.LUXURY && !effect.isInfinite()
                && effect.getType().getEffectCategory() == PotionEffectType.Category.BENEFICIAL) {
            duration = (int) (duration * (held.first() ? 2.0 : 1.5));
        }

        if (amplifier == effect.getAmplifier() && duration == effect.getDuration()) return;
        event.setCancelled(true);
        PotionEffect changed = new PotionEffect(effect.getType(), duration, amplifier,
                effect.isAmbient(), effect.hasParticles(), effect.hasIcon());
        Bukkit.getScheduler().runTask(plugin, () -> player.addPotionEffect(changed));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        combos.remove(event.getPlayer().getUniqueId());
        plugin.manager().clearEffects(event.getPlayer());
    }
}
