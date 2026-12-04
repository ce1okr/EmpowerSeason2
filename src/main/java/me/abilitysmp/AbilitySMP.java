package me.abilitysmp;

import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public final class AbilitySMP extends JavaPlugin {
    private Items items;
    private Recipes recipes;
    private AbilityManager manager;
    private File dataFile;
    private YamlConfiguration data;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        dataFile = new File(getDataFolder(), "data.yml");
        data = YamlConfiguration.loadConfiguration(dataFile);

        items = new Items(this);
        recipes = new Recipes(this);
        manager = new AbilityManager(this);
        MainAbilities mains = new MainAbilities(this);
        EnchantBoosts boosts = new EnchantBoosts(this);

        for (String id : data.getStringList("unlocked")) {
            Ability ability = Ability.byId(id);
            if (ability != null) recipes.unlock(ability);
        }

        getServer().getPluginManager().registerEvents(new ItemListener(this), this);
        getServer().getPluginManager().registerEvents(new PassiveListener(this, mains), this);
        getServer().getPluginManager().registerEvents(mains, this);
        getServer().getPluginManager().registerEvents(boosts, this);

        Commands commands = new Commands(this);
        getCommand("empower").setExecutor(commands);
        getCommand("empower").setTabCompleter(commands);
        getCommand("withdraw").setExecutor(commands);

        new PassiveTask(this, mains, boosts).runTaskTimer(this, 1L, 1L);
        mains.runTaskTimer(this, 1L, 1L);
    }

    @Override
    public void onDisable() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            manager.clearEffects(player);
        }
    }

    public Items items() {
        return items;
    }

    public AbilityManager manager() {
        return manager;
    }

    public boolean isUnlocked(Ability ability) {
        return data.getStringList("unlocked").contains(ability.id());
    }

    public void setUnlocked(Ability ability, boolean unlocked) {
        List<String> list = new ArrayList<>(data.getStringList("unlocked"));
        list.remove(ability.id());
        if (unlocked) {
            list.add(ability.id());
            recipes.unlock(ability);
        } else {
            recipes.lock(ability);
        }
        data.set("unlocked", list);
        try {
            data.save(dataFile);
        } catch (IOException e) {
            getLogger().severe("Could not save data.yml: " + e.getMessage());
        }
    }
}
