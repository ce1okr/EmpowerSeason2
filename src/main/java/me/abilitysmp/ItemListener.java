package me.abilitysmp;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/** Drinking potions, losing abilities on death, and protecting the custom items. */
public final class ItemListener implements Listener {
    private final AbilitySMP plugin;

    public ItemListener(AbilitySMP plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrink(PlayerItemConsumeEvent event) {
        Held drunk = plugin.items().readPotion(event.getItem());
        if (drunk == null) return;
        event.setCancelled(true);

        Player player = event.getPlayer();
        int slot = event.getHand() == EquipmentSlot.OFF_HAND ? 40 : player.getInventory().getHeldItemSlot();
        // Swap the items one tick later so the cancelled event cannot overwrite them
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline() || player.isDead()) return;
            if (!drunk.equals(plugin.items().readPotion(player.getInventory().getItem(slot)))) return;
            Held old = plugin.manager().get(player);
            plugin.manager().set(player, drunk);
            player.getInventory().setItem(slot, old == null ? null : plugin.items().potion(old));
            player.sendMessage(Component.text("You now have the " + drunk.title() + " Ability.",
                    drunk.ability().textColor()));
        });
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        Player victim = event.getEntity();
        Held held = plugin.manager().get(victim);
        if (held == null) return;
        Player killer = victim.getKiller();
        plugin.manager().set(victim, null);

        // A killer without an ability takes it directly; otherwise it drops
        if (killer != null && killer != victim && killer.isOnline() && plugin.manager().get(killer) == null) {
            plugin.manager().set(killer, held);
            killer.sendMessage(Component.text("You took the " + held.title() + " Ability.",
                    held.ability().textColor()));
        } else {
            victim.getWorld().dropItemNaturally(victim.getLocation(), plugin.items().potion(held));
        }
    }

    @EventHandler
    public void onItemSpawn(ItemSpawnEvent event) {
        Item item = event.getEntity();
        Held held = plugin.items().readPotion(item.getItemStack());
        if (held != null && held.first()) {
            // First Abilities are one of a kind, so they never despawn or burn
            item.setUnlimitedLifetime(true);
            item.setInvulnerable(true);
            item.setGlowing(true);
        }
    }

    @EventHandler
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        for (ItemStack item : event.getInventory().getMatrix()) {
            if (plugin.items().isFragment(item)) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onCrafter(CrafterCraftEvent event) {
        // Ability potions must be crafted by a player, not an automatic crafter
        if (plugin.items().readPotion(event.getResult()) != null) event.setCancelled(true);
    }
}
