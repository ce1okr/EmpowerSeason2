package me.abilitysmp;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ShapedRecipe;

import java.util.Map;

import static org.bukkit.Material.*;

/** Recipes for the REGULAR potions. They only exist once that First Ability is unlocked. */
public final class Recipes {
    private final AbilitySMP plugin;

    public Recipes(AbilitySMP plugin) {
        this.plugin = plugin;
    }

    private NamespacedKey key(Ability ability) {
        return new NamespacedKey(plugin, ability.id() + "_recipe");
    }

    public void unlock(Ability ability) {
        if (Bukkit.getRecipe(key(ability)) != null) return;
        switch (ability) {
            case STRENGTH -> add(ability, "ANA", "DWD", "ANA", Map.of(
                    'A', IRON_SWORD, 'N', NETHERITE_SWORD, 'D', DIAMOND_SWORD, 'W', WITHER_SKELETON_SKULL));
            case SPEED -> add(ability, "DID", "INI", "DID", Map.of(
                    'D', DIAMOND_BOOTS, 'I', IRON_BOOTS, 'N', NETHERITE_BOOTS));
            case HEART -> add(ability, "EGE", "GCG", "EGE", Map.of(
                    'E', ENCHANTED_GOLDEN_APPLE, 'G', GOLDEN_APPLE, 'C', GOLDEN_CARROT));
            case LUXURY -> add(ability, "SES", "EBE", "SES", Map.of(
                    'S', BOOKSHELF, 'E', EMERALD_BLOCK, 'B', BELL));
            case FIRE -> add(ability, "GIG", "SRS", "GIG", Map.of(
                    'G', GOLD_INGOT, 'I', NETHERITE_INGOT, 'S', NETHERITE_SCRAP, 'R', NETHERRACK));
            case OCEAN -> add(ability, "PNP", "NHN", "PNP", Map.of(
                    'P', PRISMARINE_SHARD, 'N', NAUTILUS_SHELL, 'H', HEART_OF_THE_SEA));
            case REGENERATION -> add(ability, "CEC", "EGE", "CEC", Map.of(
                    'C', CAKE, 'E', ENCHANTED_GOLDEN_APPLE, 'G', GOLDEN_APPLE));
            case INVISIBILITY -> add(ability, "SAK", "HXH", "KAS", Map.of(
                    'S', SPYGLASS, 'A', AMETHYST_SHARD, 'K', SCULK_SENSOR, 'H', DIAMOND_HOE, 'X', EXPERIENCE_BOTTLE));
            case WIND -> add(ability, "BSB", "CHC", "BSB", Map.of(
                    'B', BREEZE_ROD, 'S', SLIME_BLOCK, 'C', COBWEB, 'H', HEAVY_CORE));
            case HASTE -> add(ability, "INI", "DXD", "INI", Map.of(
                    'I', IRON_PICKAXE, 'N', NETHERITE_PICKAXE, 'D', DIAMOND_PICKAXE, 'X', DIAMOND));
        }
    }

    public void lock(Ability ability) {
        Bukkit.removeRecipe(key(ability));
    }

    private void add(Ability ability, String top, String middle, String bottom, Map<Character, Material> ingredients) {
        ShapedRecipe recipe = new ShapedRecipe(key(ability), plugin.items().potion(new Held(ability, false)));
        recipe.shape(top, middle, bottom);
        ingredients.forEach(recipe::setIngredient);
        Bukkit.addRecipe(recipe);
    }
}
