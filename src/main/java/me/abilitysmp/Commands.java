package me.abilitysmp;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class Commands implements TabExecutor {
    private final AbilitySMP plugin;

    public Commands(AbilitySMP plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("withdraw")) {
            withdraw(sender);
            return true;
        }
        if (!sender.hasPermission("abilitysmp.admin")) {
            error(sender, "Only ops can use this command.");
            return true;
        }
        if (args.length < 2) return false;

        switch (args[0].toLowerCase()) {
            case "give" -> give(sender, args);
            case "remove" -> {
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) error(sender, "That player is not online.");
                else {
                    plugin.manager().set(target, null);
                    info(sender, "Removed " + target.getName() + "'s ability.");
                }
            }
            case "check" -> {
                Player target = Bukkit.getPlayerExact(args[1]);
                if (target == null) error(sender, "That player is not online.");
                else {
                    Held held = plugin.manager().get(target);
                    info(sender, target.getName() + ": " + (held == null ? "no ability" : held.title()));
                }
            }
            case "reset" -> {
                Ability ability = Ability.byId(args[1]);
                if (ability == null) error(sender, "Unknown ability.");
                else {
                    plugin.setUnlocked(ability, false);
                    info(sender, ability.title() + " is locked again and its First Ability can be given again.");
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private void give(CommandSender sender, String[] args) {
        Player target;
        String code;
        if (args.length >= 3) {
            target = Bukkit.getPlayerExact(args[1]);
            code = args[2].toLowerCase();
        } else {
            target = sender instanceof Player player ? player : null;
            code = args[1].toLowerCase();
        }
        if (target == null) {
            error(sender, "Player not found. Use /empower give <player> <item>");
            return;
        }
        ItemStack item = plugin.items().fromCode(code);
        if (item == null) {
            error(sender, "Unknown item: " + code);
            return;
        }
        Held held = Held.parse(code);
        if (held != null && held.first()) {
            if (plugin.isUnlocked(held.ability())) {
                error(sender, "The " + held.title() + " Ability was already created. Use /empower reset "
                        + held.ability().id() + " to allow it again.");
                return;
            }
            plugin.setUnlocked(held.ability(), true);
            Bukkit.broadcast(Component.text("The First " + held.ability().title() + " Ability has been created! "
                    + "Its recipe is now unlocked for everyone.", held.ability().textColor()));
        }
        giveOrDrop(target, item);
        info(sender, "Gave " + code + " to " + target.getName() + ".");
    }

    private void withdraw(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            error(sender, "Only players can use this.");
            return;
        }
        Held held = plugin.manager().get(player);
        if (held == null) {
            error(player, "You don't have an ability.");
            return;
        }
        plugin.manager().set(player, null);
        giveOrDrop(player, plugin.items().potion(held));
        info(player, "Withdrew your " + held.title() + " Ability.");
    }

    private void giveOrDrop(Player player, ItemStack item) {
        for (ItemStack left : player.getInventory().addItem(item).values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), left);
        }
    }

    private void info(CommandSender sender, String text) {
        sender.sendMessage(Component.text(text, NamedTextColor.GREEN));
    }

    private void error(CommandSender sender, String text) {
        sender.sendMessage(Component.text(text, NamedTextColor.RED));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> options = new ArrayList<>();
        if (!command.getName().equalsIgnoreCase("empower") || !sender.hasPermission("abilitysmp.admin")) {
            return options;
        }
        if (args.length == 1) {
            options.addAll(List.of("give", "remove", "check", "reset"));
        } else if (args.length == 2 && args[0].equalsIgnoreCase("reset")) {
            Arrays.stream(Ability.values()).forEach(a -> options.add(a.id()));
        } else if (args.length == 2) {
            Bukkit.getOnlinePlayers().forEach(p -> options.add(p.getName()));
            if (args[0].equalsIgnoreCase("give")) options.addAll(plugin.items().codes());
        } else if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            options.addAll(plugin.items().codes());
        }
        String typed = args[args.length - 1].toLowerCase();
        options.removeIf(o -> !o.toLowerCase().startsWith(typed));
        return options;
    }
}
