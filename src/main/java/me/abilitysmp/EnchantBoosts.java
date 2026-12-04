package me.abilitysmp;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.Map;

/**
 * Temporary enchantments from Luxury, Fire and Haste. Each boosted item remembers its
 * original level, so the boost is removed when it leaves the ability holder.
 */
public final class EnchantBoosts implements Listener {
    private static NamespacedKey lootingKey;
    private static NamespacedKey fireAspectKey;
    private static NamespacedKey flameKey;
    private static NamespacedKey efficiencyKey;
    private static NamespacedKey unbreakingKey;

    private final AbilitySMP plugin;

    public EnchantBoosts(AbilitySMP plugin) {
        this.plugin = plugin;
        lootingKey = new NamespacedKey(plugin, "boost_looting");
        fireAspectKey = new NamespacedKey(plugin, "boost_fire_aspect");
        flameKey = new NamespacedKey(plugin, "boost_flame");
        efficiencyKey = new NamespacedKey(plugin, "boost_efficiency");
        unbreakingKey = new NamespacedKey(plugin, "boost_unbreaking");
    }

    public void update(Player player) {
        Held held = plugin.manager().get(player);
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (item == null || item.getType().isAir()) continue;
            if (sync(item, wanted(held, item.getType()))) inventory.setItem(slot, item);
        }
    }

    private static Map<Enchantment, Integer> wanted(Held held, Material type) {
        Map<Enchantment, Integer> wanted = new HashMap<>();
        if (held == null) return wanted;
        boolean sword = Tag.ITEMS_SWORDS.isTagged(type);
        if (held.ability() == Ability.LUXURY) {
            boolean weapon = sword || Tag.ITEMS_AXES.isTagged(type) || Tag.ITEMS_SPEARS.isTagged(type)
                    || type == Material.MACE || type == Material.TRIDENT
                    || type == Material.BOW || type == Material.CROSSBOW;
            if (weapon) wanted.put(Enchantment.LOOTING, 5);
        } else if (held.ability() == Ability.FIRE) {
            if (sword) wanted.put(Enchantment.FIRE_ASPECT, 1);
            if (type == Material.BOW) wanted.put(Enchantment.FLAME, 1);
        } else if (held.ability() == Ability.HASTE) {
            boolean tool = Tag.ITEMS_PICKAXES.isTagged(type) || Tag.ITEMS_AXES.isTagged(type)
                    || Tag.ITEMS_SHOVELS.isTagged(type) || Tag.ITEMS_HOES.isTagged(type);
            if (tool) {
                int level = held.first() ? 10 : 7;
                wanted.put(Enchantment.EFFICIENCY, level);
                wanted.put(Enchantment.UNBREAKING, level);
            }
        }
        return wanted;
    }

    private static boolean sync(ItemStack item, Map<Enchantment, Integer> wanted) {
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return false;
        boolean changed = false;
        changed |= syncOne(meta, Enchantment.LOOTING, lootingKey, wanted.get(Enchantment.LOOTING));
        changed |= syncOne(meta, Enchantment.FIRE_ASPECT, fireAspectKey, wanted.get(Enchantment.FIRE_ASPECT));
        changed |= syncOne(meta, Enchantment.FLAME, flameKey, wanted.get(Enchantment.FLAME));
        changed |= syncOne(meta, Enchantment.EFFICIENCY, efficiencyKey, wanted.get(Enchantment.EFFICIENCY));
        changed |= syncOne(meta, Enchantment.UNBREAKING, unbreakingKey, wanted.get(Enchantment.UNBREAKING));
        if (changed) item.setItemMeta(meta);
        return changed;
    }

    /** The stored value is {original level, boosted level}. */
    private static boolean syncOne(ItemMeta meta, Enchantment enchantment, NamespacedKey key, Integer target) {
        PersistentDataContainer data = meta.getPersistentDataContainer();
        int[] stored = data.get(key, PersistentDataType.INTEGER_ARRAY);
        if (stored != null) {
            if (target != null && target == stored[1] && meta.getEnchantLevel(enchantment) == target) return false;
            if (meta.getEnchantLevel(enchantment) == stored[1]) {
                meta.removeEnchant(enchantment);
                if (stored[0] > 0) meta.addEnchant(enchantment, stored[0], true);
            }
            data.remove(key);
            if (target == null) return true;
        }
        int current = meta.getEnchantLevel(enchantment);
        if (target == null || current >= target) return stored != null;
        data.set(key, PersistentDataType.INTEGER_ARRAY, new int[]{current, target});
        meta.addEnchant(enchantment, target, true);
        return true;
    }

    public static void stripInventory(Inventory inventory) {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (item == null || item.getType().isAir()) continue;
            if (sync(item, Map.of())) inventory.setItem(slot, item);
        }
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        ItemStack item = event.getItemDrop().getItemStack();
        if (sync(item, Map.of())) event.getItemDrop().setItemStack(item);
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        event.getDrops().forEach(item -> sync(item, Map.of()));
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        // Remove boosts from anything left in a chest or other container
        if (event.getInventory().getHolder() != event.getPlayer()) stripInventory(event.getInventory());
    }
}
