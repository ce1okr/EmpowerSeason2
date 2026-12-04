package me.abilitysmp;

import com.destroystokyo.paper.event.player.PlayerJumpEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.util.TriState;
import org.bukkit.Bukkit;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerToggleSneakEvent;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Main abilities, their cooldowns and timed effects. Times are in server ticks (20 = 1 second). */
public final class MainAbilities extends BukkitRunnable implements Listener {
    private record Target(UUID id, long until) {
    }

    private record Timed(long until, UUID caster) {
    }

    private static final class Wind {
        double startY;
        double height;
        double damage;
        int age;
        boolean rising = true;
    }

    private static final class Dash {
        Vector step;
        int ticks = 10;
    }

    private static final class Regen {
        long until;
        int progress;
    }

    private final AbilitySMP plugin;
    private long now;

    private final Map<UUID, Map<Ability, Long>> cooldowns = new HashMap<>();
    private final Map<UUID, Target> targets = new HashMap<>();
    private final Map<UUID, Timed> burning = new HashMap<>();
    private final Map<UUID, Timed> drowning = new HashMap<>();
    private final Map<UUID, Timed> weakened = new HashMap<>();
    private final Map<UUID, Long> hidden = new HashMap<>();
    private final Map<UUID, Long> hasted = new HashMap<>();
    private final Map<UUID, Long> luxury = new HashMap<>();
    private final Map<UUID, Wind> winds = new HashMap<>();
    private final Map<UUID, Dash> dashes = new HashMap<>();
    private final Map<UUID, Regen> regens = new HashMap<>();
    private final Map<UUID, long[]> sneaks = new HashMap<>();

    public MainAbilities(AbilitySMP plugin) {
        this.plugin = plugin;
    }

    public boolean isBurning(Player player) {
        return burning.containsKey(player.getUniqueId());
    }

    public boolean isLuxuryActive(Player player) {
        return luxury.getOrDefault(player.getUniqueId(), 0L) > now;
    }

    public void rememberTarget(Player attacker, Player victim) {
        long memory = plugin.getConfig().getLong("target-memory-seconds", 30) * 20;
        targets.put(attacker.getUniqueId(), new Target(victim.getUniqueId(), now + memory));
    }

    public void addRegeneration(Player player, int ticks) {
        Regen regen = regens.computeIfAbsent(player.getUniqueId(), id -> new Regen());
        regen.until = now + ticks;
    }

    // ---------- Activation ----------

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != Action.RIGHT_CLICK_AIR && event.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        tryActivate(event.getPlayer());
    }

    @EventHandler
    public void onInteractEntity(PlayerInteractEntityEvent event) {
        if (event.getHand() == EquipmentSlot.HAND) tryActivate(event.getPlayer());
    }

    /** Backup trigger: Minecraft sends nothing when you right-click the air with empty hands. */
    @EventHandler
    public void onSwapHands(PlayerSwapHandItemsEvent event) {
        if (tryActivate(event.getPlayer())) event.setCancelled(true);
    }

    private boolean tryActivate(Player player) {
        if (!player.isSneaking() || !player.getInventory().getItemInMainHand().getType().isAir()) return false;
        Held held = plugin.manager().get(player);
        // Speed's Main is the dash, and it has its own controls
        if (held == null || held.ability() == Ability.SPEED) return false;
        if (onCooldown(player, held.ability())) return true;

        boolean first = held.first();
        int cooldownSeconds;
        switch (held.ability()) {
            case STRENGTH -> {
                return false; // the combo is always active
            }
            case HEART -> {
                double max = player.getAttribute(Attribute.MAX_HEALTH).getValue();
                if (player.getHealth() >= max) return fail(player, "You are already at full health.");
                player.setHealth(max);
                cooldownSeconds = first ? 100 : 115;
            }
            case LUXURY -> {
                int ticks = (first ? 300 : 180) * 20;
                player.addPotionEffect(new PotionEffect(PotionEffectType.HERO_OF_THE_VILLAGE, ticks, 4));
                luxury.put(player.getUniqueId(), now + ticks);
                cooldownSeconds = 600;
            }
            case FIRE -> {
                Player target = target(player);
                if (target == null) return fail(player, "Hit a player first.");
                target.removePotionEffect(PotionEffectType.FIRE_RESISTANCE);
                burning.put(target.getUniqueId(), new Timed(now + (first ? 200 : 160), player.getUniqueId()));
                cooldownSeconds = first ? 50 : 80;
            }
            case OCEAN -> {
                Player target = target(player);
                if (target == null) return fail(player, "Hit a player first.");
                drowning.put(target.getUniqueId(), new Timed(now + (first ? 400 : 300), player.getUniqueId()));
                cooldownSeconds = 80;
            }
            case REGENERATION -> {
                Player target = target(player);
                if (target == null) return fail(player, "Hit a player first.");
                int seconds = first ? 30 : 20;
                weakened.put(target.getUniqueId(), new Timed(now + seconds * 20L, player.getUniqueId()));
                limitHealth(target);
                cooldownSeconds = seconds + (first ? 90 : 85);
            }
            case INVISIBILITY -> {
                hidden.put(player.getUniqueId(), now + 1200);
                cooldownSeconds = 60 + (first ? 120 : 180);
            }
            case WIND -> {
                Wind wind = new Wind();
                wind.startY = player.getY();
                wind.height = first ? 30 : 20;
                wind.damage = first ? 12 : 9;
                winds.put(player.getUniqueId(), wind);
                cooldownSeconds = first ? 80 : 100;
            }
            case HASTE -> {
                int seconds = first ? 15 : 10;
                hasted.put(player.getUniqueId(), now + seconds * 20L);
                plugin.manager().modifier(player, Attribute.ATTACK_SPEED, "haste_main", 2.0,
                        AttributeModifier.Operation.MULTIPLY_SCALAR_1);
                cooldownSeconds = seconds + 80;
            }
            default -> {
                return false;
            }
        }
        setCooldown(player, held.ability(), cooldownSeconds);
        player.sendActionBar(Component.text(held.title() + " activated!", held.ability().textColor()));
        return true;
    }

    private boolean fail(Player player, String message) {
        player.sendActionBar(Component.text(message, NamedTextColor.RED));
        return true;
    }

    private boolean onCooldown(Player player, Ability ability) {
        long until = cooldowns.getOrDefault(player.getUniqueId(), Map.of()).getOrDefault(ability, 0L);
        if (until <= now) return false;
        fail(player, ability.title() + " cooldown: " + ((until - now + 19) / 20) + "s");
        return true;
    }

    private void setCooldown(Player player, Ability ability, int seconds) {
        cooldowns.computeIfAbsent(player.getUniqueId(), id -> new EnumMap<>(Ability.class))
                .put(ability, now + seconds * 20L);
    }

    private Player target(Player attacker) {
        Target target = targets.get(attacker.getUniqueId());
        if (target == null || target.until() < now) return null;
        Player player = Bukkit.getPlayer(target.id());
        if (player == null || player.isDead() || !player.getWorld().equals(attacker.getWorld())) return null;
        return player;
    }

    // ---------- Speed dash: crouch twice, then jump ----------

    @EventHandler
    public void onSneak(PlayerToggleSneakEvent event) {
        if (!event.isSneaking() || !plugin.manager().has(event.getPlayer(), Ability.SPEED)) return;
        long[] times = sneaks.computeIfAbsent(event.getPlayer().getUniqueId(), id -> new long[]{-1000, -1000});
        times[0] = times[1];
        times[1] = now;
    }

    @EventHandler(ignoreCancelled = true)
    public void onJump(PlayerJumpEvent event) {
        Player player = event.getPlayer();
        Held held = plugin.manager().get(player);
        long[] times = sneaks.get(player.getUniqueId());
        if (held == null || held.ability() != Ability.SPEED || times == null) return;
        if (times[1] - times[0] > 20 || now - times[1] > 30) return;
        sneaks.remove(player.getUniqueId());
        if (onCooldown(player, Ability.SPEED)) return;

        Vector direction = player.getLocation().getDirection().setY(0);
        if (direction.lengthSquared() < 0.01) return; // looking straight up or down
        Dash dash = new Dash();
        dash.step = direction.normalize().multiply((held.first() ? 15 : 10) / 10.0);
        dashes.put(player.getUniqueId(), dash);
        setCooldown(player, Ability.SPEED, 15);
    }

    // ---------- Wind slam and Fire damage ----------

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSlam(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player attacker) || !(event.getEntity() instanceof Player victim)) return;
        Wind wind = winds.get(attacker.getUniqueId());
        if (wind == null || victim.getY() >= attacker.getY()) return;
        event.setDamage(wind.damage); // armor still reduces this
        winds.remove(attacker.getUniqueId());
    }

    @EventHandler(ignoreCancelled = true)
    public void onFireTick(EntityDamageEvent event) {
        // The burn deals its own damage, so skip the normal fire damage to avoid doubling it
        if (event.getCause() == EntityDamageEvent.DamageCause.FIRE_TICK
                && burning.containsKey(event.getEntity().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    // ---------- Every tick ----------

    @Override
    public void run() {
        now++;

        burning.entrySet().removeIf(entry -> {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null || player.isDead()) return true;
            if (now >= entry.getValue().until()) {
                player.setVisualFire(TriState.NOT_SET);
                player.setFireTicks(0);
                return true;
            }
            player.setVisualFire(TriState.TRUE);
            return false;
        });
        damageOverTime(burning, DamageType.ON_FIRE, 1.0);

        drowning.entrySet().removeIf(entry -> {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null || player.isDead() || now >= entry.getValue().until()) return true;
            player.setRemainingAir(0);
            return false;
        });
        damageOverTime(drowning, DamageType.DROWN, 2.0);

        weakened.entrySet().removeIf(entry -> {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null) return true;
            if (now < entry.getValue().until()) {
                limitHealth(player);
                return false;
            }
            plugin.manager().modifier(player, Attribute.MAX_HEALTH, "weakened", 0,
                    AttributeModifier.Operation.ADD_NUMBER);
            return true;
        });

        hidden.entrySet().removeIf(entry -> {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null) return true;
            boolean done = now >= entry.getValue() || !plugin.manager().has(player, Ability.INVISIBILITY);
            if (done) showEquipment(player, true);
            else if (now % 2 == 0) showEquipment(player, false);
            return done;
        });

        hasted.entrySet().removeIf(entry -> {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null) return true;
            if (now < entry.getValue() && plugin.manager().has(player, Ability.HASTE)) return false;
            plugin.manager().modifier(player, Attribute.ATTACK_SPEED, "haste_main", 0,
                    AttributeModifier.Operation.MULTIPLY_SCALAR_1);
            return true;
        });

        winds.entrySet().removeIf(entry -> {
            Player player = Bukkit.getPlayer(entry.getKey());
            Wind wind = entry.getValue();
            if (player == null || player.isDead() || !plugin.manager().has(player, Ability.WIND)) return true;
            wind.age++;
            if (wind.rising) {
                if (player.getY() >= wind.startY + wind.height || wind.age > 40) {
                    wind.rising = false;
                    player.setVelocity(new Vector(0, 0.1, 0));
                } else {
                    player.setVelocity(new Vector(0, 1.2, 0));
                }
                return false;
            }
            return wind.age > 200 || (wind.age > 10 && player.isOnGround());
        });

        dashes.entrySet().removeIf(entry -> {
            Player player = Bukkit.getPlayer(entry.getKey());
            Dash dash = entry.getValue();
            if (player == null || player.isDead()) return true;
            if (dash.ticks-- > 0) {
                player.setVelocity(dash.step);
                return false;
            }
            player.setVelocity(new Vector(0, 0, 0));
            return true;
        });

        // Same healing rate as Regeneration II (half a heart every 25 ticks), saved up between hits
        regens.forEach((id, regen) -> {
            Player player = Bukkit.getPlayer(id);
            if (player == null || player.isDead() || now > regen.until) return;
            if (++regen.progress < 25) return;
            regen.progress = 0;
            player.heal(1.0);
        });
    }

    private void damageOverTime(Map<UUID, Timed> effects, DamageType type, double amount) {
        if (now % 20 != 0) return;
        // Copy first: a death caused here changes the map
        for (UUID id : effects.keySet().toArray(new UUID[0])) {
            Player player = Bukkit.getPlayer(id);
            Timed timed = effects.get(id);
            if (player == null || timed == null) continue;
            Player caster = Bukkit.getPlayer(timed.caster());
            // Credit the kill to the caster
            if (caster != null) player.setKiller(caster);
            player.damage(amount, DamageSource.builder(type).build());
        }
    }

    private void limitHealth(Player player) {
        var attribute = player.getAttribute(Attribute.MAX_HEALTH);
        var current = attribute.getModifier(new org.bukkit.NamespacedKey(plugin, "weakened"));
        double without = attribute.getValue() - (current == null ? 0 : current.getAmount());
        plugin.manager().modifier(player, Attribute.MAX_HEALTH, "weakened", Math.min(0, 16 - without),
                AttributeModifier.Operation.ADD_NUMBER);
    }

    /** Sends other players either empty equipment (invisible) or the real equipment. */
    private void showEquipment(Player player, boolean real) {
        EntityEquipment equipment = player.getEquipment();
        Map<EquipmentSlot, ItemStack> items = new EnumMap<>(EquipmentSlot.class);
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HAND, EquipmentSlot.OFF_HAND,
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            items.put(slot, real ? equipment.getItem(slot) : ItemStack.empty());
        }
        for (Player viewer : player.getWorld().getPlayers()) {
            if (!viewer.equals(player)) viewer.sendEquipmentChange(player, items);
        }
    }

    // ---------- Cleanup ----------

    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(PlayerDeathEvent event) {
        if (!event.isCancelled()) cleanup(event.getEntity());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        cleanup(event.getPlayer());
    }

    private void cleanup(Player player) {
        UUID id = player.getUniqueId();
        if (burning.remove(id) != null) {
            player.setVisualFire(TriState.NOT_SET);
            player.setFireTicks(0);
        }
        drowning.remove(id);
        if (weakened.remove(id) != null) {
            plugin.manager().modifier(player, Attribute.MAX_HEALTH, "weakened", 0,
                    AttributeModifier.Operation.ADD_NUMBER);
        }
        if (hidden.remove(id) != null) showEquipment(player, true);
        hasted.remove(id);
        luxury.remove(id);
        winds.remove(id);
        dashes.remove(id);
        regens.remove(id);
        sneaks.remove(id);
        targets.remove(id);
    }
}
