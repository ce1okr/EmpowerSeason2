package me.abilitysmp;

import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.List;

/** Stores which ability each player has, and handles effects and attribute changes. */
public final class AbilityManager {
    private final AbilitySMP plugin;
    private final NamespacedKey abilityKey;

    public AbilityManager(AbilitySMP plugin) {
        this.plugin = plugin;
        this.abilityKey = new NamespacedKey(plugin, "ability");
    }

    public Held get(Player player) {
        return Held.parse(player.getPersistentDataContainer().get(abilityKey, PersistentDataType.STRING));
    }

    public boolean has(Player player, Ability ability) {
        Held held = get(player);
        return held != null && held.ability() == ability;
    }

    public void set(Player player, Held held) {
        clearEffects(player);
        if (held == null) {
            player.getPersistentDataContainer().remove(abilityKey);
        } else {
            player.getPersistentDataContainer().set(abilityKey, PersistentDataType.STRING, held.code());
        }
    }

    /** Removes everything the current ability added. */
    public void clearEffects(Player player) {
        Held held = get(player);
        if (held != null) {
            for (PotionEffectType type : permanentTypes(held.ability())) {
                PotionEffect effect = player.getPotionEffect(type);
                if (effect != null && effect.isInfinite()) player.removePotionEffect(type);
            }
        }
        modifier(player, Attribute.MAX_HEALTH, "heart_bonus", 0, AttributeModifier.Operation.ADD_NUMBER);
        modifier(player, Attribute.MAX_HEALTH, "nether_bonus", 0, AttributeModifier.Operation.ADD_NUMBER);
        modifier(player, Attribute.WATER_MOVEMENT_EFFICIENCY, "ocean_swim", 0, AttributeModifier.Operation.ADD_NUMBER);
        modifier(player, Attribute.ATTACK_SPEED, "haste_main", 0, AttributeModifier.Operation.MULTIPLY_SCALAR_1);
        EnchantBoosts.stripInventory(player.getInventory());
    }

    private List<PotionEffectType> permanentTypes(Ability ability) {
        return switch (ability) {
            case STRENGTH -> List.of(PotionEffectType.STRENGTH);
            case SPEED -> List.of(PotionEffectType.SPEED);
            case LUXURY -> List.of(PotionEffectType.LUCK);
            case FIRE -> List.of(PotionEffectType.FIRE_RESISTANCE);
            case OCEAN -> List.of(PotionEffectType.WATER_BREATHING);
            case INVISIBILITY -> List.of(PotionEffectType.INVISIBILITY);
            case WIND -> List.of(PotionEffectType.WEAVING);
            default -> List.of();
        };
    }

    /** Sets (or removes, when amount is 0) one of this plugin's attribute modifiers. */
    public void modifier(Player player, Attribute attribute, String name, double amount,
                         AttributeModifier.Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) return;
        NamespacedKey key = new NamespacedKey(plugin, name);
        AttributeModifier current = instance.getModifier(key);
        if (current != null && current.getAmount() == amount) return;
        if (current != null) instance.removeModifier(key);
        if (amount != 0) instance.addTransientModifier(new AttributeModifier(key, amount, operation));
        double max = player.getAttribute(Attribute.MAX_HEALTH).getValue();
        if (!player.isDead() && player.getHealth() > max) player.setHealth(max);
    }
}
