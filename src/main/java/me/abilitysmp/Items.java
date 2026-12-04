package me.abilitysmp;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.ArrayList;
import java.util.List;

public final class Items {
    private final NamespacedKey potionKey;
    private final NamespacedKey fragmentKey;

    public Items(AbilitySMP plugin) {
        potionKey = new NamespacedKey(plugin, "potion");
        fragmentKey = new NamespacedKey(plugin, "fragment");
    }

    public ItemStack potion(Held held) {
        ItemStack item = new ItemStack(Material.POTION);
        PotionMeta meta = (PotionMeta) item.getItemMeta();
        meta.setColor(Color.fromRGB(held.ability().rgb()));
        meta.customName(name(held.title() + " Ability", held.ability()));
        meta.lore(List.of(Component.text(held.first() ? "The original. Drink to claim." : "Drink to gain this ability.",
                NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)));
        if (held.first()) meta.setEnchantmentGlintOverride(true);
        meta.getPersistentDataContainer().set(potionKey, PersistentDataType.STRING, held.code());
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack fragment(Ability ability) {
        ItemStack item = new ItemStack(Material.PRISMARINE_CRYSTALS);
        ItemMeta meta = item.getItemMeta();
        meta.customName(name(ability.title() + " Fragment", ability));
        meta.setEnchantmentGlintOverride(true);
        meta.getPersistentDataContainer().set(fragmentKey, PersistentDataType.STRING, ability.id());
        item.setItemMeta(meta);
        return item;
    }

    private Component name(String text, Ability ability) {
        return Component.text(text, ability.textColor()).decoration(TextDecoration.ITALIC, false);
    }

    public Held readPotion(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        return Held.parse(item.getItemMeta().getPersistentDataContainer().get(potionKey, PersistentDataType.STRING));
    }

    public boolean isFragment(ItemStack item) {
        return item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(fragmentKey, PersistentDataType.STRING);
    }

    /** Builds an item from a code name such as fire_first_ability. Returns null if unknown. */
    public ItemStack fromCode(String code) {
        Held held = Held.parse(code);
        if (held != null) return potion(held);
        if (code.endsWith("_fragment")) {
            Ability ability = Ability.byId(code.substring(0, code.length() - "_fragment".length()));
            if (ability != null) return fragment(ability);
        }
        return null;
    }

    public List<String> codes() {
        List<String> codes = new ArrayList<>();
        for (Ability ability : Ability.values()) {
            codes.add(ability.id() + "_ability");
            codes.add(ability.id() + "_first_ability");
            codes.add(ability.id() + "_fragment");
        }
        return codes;
    }
}
