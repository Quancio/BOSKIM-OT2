package pl.boskimlot;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Enemy;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.Team;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Cala logika mlota: efekty pasywne, rzut, lot, Gniew Burzy, sprzatanie.
 * Dziala na JEDNYM zadaniu co tick - zadnych "wiszacych" taskow per gracz.
 */
final class HammerManager {

    private static final PotionEffectType[] BUFF_TYPES = {
            PotionEffectType.SPEED, PotionEffectType.STRENGTH,
            PotionEffectType.RESISTANCE, PotionEffectType.FIRE_RESISTANCE};
    /** Amplifier: 1 = poziom II, 0 = poziom I. */
    private static final int[] BUFF_LEVELS = {1, 1, 0, 0};
    private static final int BUFF_DURATION = 30;
    private static final int STORM_RING_TICKS = 10;

    private final BoskiMlotPlugin plugin;
    private final HammerItem hammerItem;
    private final Settings settings;
    /** Zapasowa kopia rzuconego mlota w danych gracza (ochrona przed utrata po crashu). */
    private final NamespacedKey pendingKey;

    private final Map<UUID, ThrownHammer> throwns = new HashMap<>();
    private final Map<UUID, Flight> flights = new HashMap<>();
    private final List<StormWave> waves = new ArrayList<>();
    private final Set<UUID> buffed = new HashSet<>();
    private final Map<UUID, Long> cdThrow = new HashMap<>();
    private final Map<UUID, Long> cdFlight = new HashMap<>();
    private final Map<UUID, Long> cdStorm = new HashMap<>();
    private final Map<UUID, Long> lastMelee = new HashMap<>();
    private final Map<UUID, Long> noFallUntil = new HashMap<>();

    private long tick;
    private boolean suppressed;
    private BukkitTask task;

    HammerManager(BoskiMlotPlugin plugin, HammerItem hammerItem, Settings settings) {
        this.plugin = plugin;
        this.hammerItem = hammerItem;
        this.settings = settings;
        this.pendingKey = new NamespacedKey(plugin, "pending_hammer");
    }

    // ======================================================================
    // cykl zycia
    // ======================================================================

    void start() {
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
    }

    /** Wywolywane z onDisable: zwraca mloty, usuwa byty, zdejmuje efekty. */
    void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (ThrownHammer t : new ArrayList<>(throwns.values())) {
            t.remove();
            Player p = Bukkit.getPlayer(t.ownerId);
            if (p != null) {
                clearPending(p);
                giveBack(p, t.item, t.slot);
            }
        }
        throwns.clear();
        flights.clear();
        waves.clear();
        for (UUID id : buffed) {
            Player p = Bukkit.getPlayer(id);
            if (p != null) {
                stripBuffs(p);
            }
        }
        buffed.clear();
        cdThrow.clear();
        cdFlight.clear();
        cdStorm.clear();
        lastMelee.clear();
        noFallUntil.clear();
    }

    boolean isSuppressed() {
        return suppressed;
    }

    boolean holdsHammer(Player p) {
        PlayerInventory inv = p.getInventory();
        return hammerItem.isHammer(inv.getItemInMainHand()) || hammerItem.isHammer(inv.getItemInOffHand());
    }

    boolean preventsFall(Player p) {
        if (holdsHammer(p)) {
            return true;
        }
        Long until = noFallUntil.get(p.getUniqueId());
        return until != null && until > tick;
    }

    // ======================================================================
    // glowna petla
    // ======================================================================

    private void tick() {
        tick++;
        tickThrows();
        tickFlights();
        tickWaves();
        if (tick % 5 == 0) {
            tickPassives();
        }
        if (tick % 200 == 0) {
            purge();
        }
    }

    private void purge() {
        cdThrow.values().removeIf(v -> v <= tick);
        cdFlight.values().removeIf(v -> v <= tick);
        cdStorm.values().removeIf(v -> v <= tick);
        noFallUntil.values().removeIf(v -> v <= tick);
        lastMelee.values().removeIf(v -> tick - v > 40);
    }

    // ======================================================================
    // efekty pasywne
    // ======================================================================

    private void tickPassives() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            UUID id = p.getUniqueId();
            if (!p.isDead() && holdsHammer(p) && p.hasPermission("boskimlot.use")) {
                buffed.add(id);
                for (int i = 0; i < BUFF_TYPES.length; i++) {
                    PotionEffect cur = p.getPotionEffect(BUFF_TYPES[i]);
                    if (cur == null || cur.getAmplifier() < BUFF_LEVELS[i] || cur.getDuration() <= 15) {
                        p.addPotionEffect(new PotionEffect(BUFF_TYPES[i], BUFF_DURATION, BUFF_LEVELS[i],
                                false, false, true));
                    }
                }
            } else if (buffed.remove(id)) {
                stripBuffs(p);
            }
        }
    }

    /** Zdejmuje tylko te efekty, ktore wygladaja na nasze (ten sam poziom, krotki czas). */
    private void stripBuffs(Player p) {
        for (int i = 0; i < BUFF_TYPES.length; i++) {
            PotionEffect cur = p.getPotionEffect(BUFF_TYPES[i]);
            if (cur != null && cur.getAmplifier() == BUFF_LEVELS[i] && cur.getDuration() <= BUFF_DURATION) {
                p.removePotionEffect(BUFF_TYPES[i]);
            }
        }
    }

    // ======================================================================
    // uderzenie wrecz
    // ======================================================================

    void onMelee(Player p, LivingEntity target, double finalDamage) {
        if (finalDamage <= 0.0) {
            return;
        }
        UUID id = p.getUniqueId();
        Long last = lastMelee.get(id);
        if (last != null && tick - last < 8) {
            return;
        }
        lastMelee.put(id, tick);
        Fx.impact(target);
        launch(target, p.getLocation().toVector(), settings.meleeKnockback, settings.meleeKnockbackY);
    }

    // ======================================================================
    // wspolne: cele, obrazenia, odrzut
    // ======================================================================

    boolean isValidTarget(Player owner, Entity e, boolean hostileOnly) {
        if (!(e instanceof LivingEntity le)) {
            return false;
        }
        if (e.equals(owner) || le instanceof ArmorStand || e.isDead() || !e.isValid() || e.isInvulnerable()) {
            return false;
        }
        if (e.hasMetadata("NPC")) { // np. Citizens
            return false;
        }
        if (le instanceof Tameable tameable && tameable.isTamed()) {
            return false; // oswojone zwierzaki sa nietykalne
        }
        if (le instanceof Player other) {
            if (!settings.hitPlayers || !other.getWorld().getPVP()) {
                return false;
            }
            GameMode gm = other.getGameMode();
            if (gm == GameMode.CREATIVE || gm == GameMode.SPECTATOR) {
                return false;
            }
            Team team = owner.getScoreboard().getEntryTeam(owner.getName());
            return team == null || !team.hasEntry(other.getName()) || team.allowFriendlyFire();
        }
        return !hostileOnly || le instanceof Enemy;
    }

    /** Piorun (wizualny) + obrazenia od gracza + odrzut. Nigdy nie rani wlasciciela. */
    void strike(Player owner, LivingEntity target, double damage, Vector from, double knockback, double knockbackY) {
        Fx.impact(target);
        suppressed = true; // nasze obrazenia nie moga wywolywac efektow "uderzenia wrecz" drugi raz
        try {
            target.setNoDamageTicks(0);
            target.damage(damage, owner);
        } finally {
            suppressed = false;
        }
        launch(target, from, knockback, knockbackY);
    }

    private void launch(LivingEntity target, Vector from, double horizontal, double vertical) {
        Vector push = target.getLocation().toVector().subtract(from);
        push.setY(0);
        if (push.lengthSquared() < 1.0E-4) {
            push = new Vector(Math.random() - 0.5, 0, Math.random() - 0.5);
            if (push.lengthSquared() < 1.0E-6) {
                push = new Vector(1, 0, 0);
            }
        }
        push.normalize().multiply(horizontal);
        push.setY(vertical);
        final Vector velocity = push;
        // tick pozniej, zeby nie nadpisal tego wanilowy odrzut
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (target.isValid() && !target.isDead()) {
                target.setVelocity(velocity);
            }
        });
    }

    private boolean cooling(Player p, Map<UUID, Long> map, String name) {
        Long until = map.get(p.getUniqueId());
        if (until == null || until <= tick) {
            return false;
        }
        double sec = (until - tick) / 20.0;
        p.sendActionBar(Component.text(name + " odpoczywa: " + String.format(Locale.ROOT, "%.1f", sec) + " s",
                NamedTextColor.GRAY));
        return true;
    }

    // ======================================================================
    // RZUT (PPM)
    // ======================================================================

    boolean tryThrow(Player p, EquipmentSlot hand) {
        UUID id = p.getUniqueId();
        if (throwns.containsKey(id)) {
            return false;
        }
        if (cooling(p, cdThrow, "Rzut")) {
            return false;
        }
        ItemStack held = p.getInventory().getItem(hand);
        if (!hammerItem.isHammer(held)) {
            return false;
        }
        int slot = hand == EquipmentSlot.OFF_HAND ? 40 : p.getInventory().getHeldItemSlot();
        ItemStack copy = held.clone();
        copy.setAmount(1);

        ThrownHammer thrown;
        try {
            thrown = new ThrownHammer(this, settings, p, copy, slot);
        } catch (RuntimeException ex) {
            plugin.getLogger().log(Level.WARNING, "Nie udalo sie stworzyc rzuconego mlota", ex);
            return false; // nic nie zostalo zabrane z reki
        }
        // 1) zapas w danych gracza, 2) dopiero potem zabieramy z reki => nigdy nie ma "dziury" ani duplikatu
        p.getPersistentDataContainer().set(pendingKey, PersistentDataType.BYTE_ARRAY, copy.serializeAsBytes());
        p.getInventory().setItem(hand, null);
        throwns.put(id, thrown);
        Fx.throwStart(p);
        return true;
    }

    private void tickThrows() {
        if (throwns.isEmpty()) {
            return;
        }
        for (ThrownHammer t : new ArrayList<>(throwns.values())) {
            Player owner = Bukkit.getPlayer(t.ownerId);
            boolean done;
            try {
                done = owner == null || t.step(owner);
            } catch (RuntimeException ex) {
                plugin.getLogger().log(Level.SEVERE, "Blad rzutu mlotem - zwracam przedmiot", ex);
                done = true;
            }
            if (done) {
                finishThrow(t, owner);
            }
        }
    }

    private void finishThrow(ThrownHammer t, Player owner) {
        throwns.remove(t.ownerId);
        t.remove();
        if (owner == null || !owner.isOnline()) {
            return; // zapasowa kopia w danych gracza odda mlot po ponownym wejsciu
        }
        clearPending(owner);
        giveBack(owner, t.item, t.slot);
        cdThrow.put(owner.getUniqueId(), tick + settings.throwCooldownTicks);
        Fx.catchHammer(owner);
    }

    private void clearPending(Player p) {
        p.getPersistentDataContainer().remove(pendingKey);
    }

    /** Wkłada mlot w pierwotny slot, a jak zajety - do ekwipunku, a jak pelny - rzuca pod nogi. */
    private void giveBack(Player p, ItemStack stack, int slot) {
        PlayerInventory inv = p.getInventory();
        if (slot >= 0) {
            ItemStack current = inv.getItem(slot);
            if (current == null || current.getType().isAir()) {
                inv.setItem(slot, stack);
                return;
            }
        }
        for (ItemStack left : inv.addItem(stack).values()) {
            Item drop = p.getWorld().dropItem(p.getLocation(), left);
            drop.setOwner(p.getUniqueId());
            drop.setUnlimitedLifetime(true);
        }
    }

    /** Po wejsciu na serwer: jesli mlot "byl w locie" w chwili crasha/wyjscia, oddaj go. */
    void recoverPending(Player p) {
        byte[] data = p.getPersistentDataContainer().get(pendingKey, PersistentDataType.BYTE_ARRAY);
        if (data == null || throwns.containsKey(p.getUniqueId())) {
            return;
        }
        clearPending(p);
        try {
            giveBack(p, ItemStack.deserializeBytes(data), -1);
            p.sendMessage(Component.text("Twój BOSKI MŁOT wrócił do Ciebie.", NamedTextColor.AQUA));
        } catch (RuntimeException ex) {
            plugin.getLogger().log(Level.SEVERE, "Nie udalo sie odtworzyc mlota gracza " + p.getName(), ex);
        }
    }

    // ======================================================================
    // LOT (Shift + PPM)
    // ======================================================================

    boolean tryFlight(Player p) {
        UUID id = p.getUniqueId();
        if (flights.containsKey(id)) {
            return false;
        }
        if (cooling(p, cdFlight, "Lot")) {
            return false;
        }
        flights.put(id, new Flight(settings.flightTicks));
        cdFlight.put(id, tick + settings.flightCooldownTicks);
        Fx.flightStart(p);
        return true;
    }

    private void tickFlights() {
        if (flights.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, Flight>> it = flights.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Flight> entry = it.next();
            Flight f = entry.getValue();
            Player p = Bukkit.getPlayer(entry.getKey());
            if (p == null || !p.isOnline() || p.isDead() || !holdsHammer(p)
                    || f.age >= f.max || (f.age > 6 && isGrounded(p))) {
                it.remove();
                if (p != null && p.isOnline() && !p.isDead()) {
                    Fx.flightEnd(p);
                }
                continue;
            }
            try {
                fly(p, f);
            } catch (RuntimeException ex) {
                plugin.getLogger().log(Level.WARNING, "Blad lotu mlotem", ex);
                it.remove();
            }
        }
    }

    private void fly(Player p, Flight f) {
        f.age++;
        Vector velocity = p.getEyeLocation().getDirection();
        velocity.setY(velocity.getY() + settings.flightUpBias);
        velocity.normalize().multiply(settings.flightSpeed);
        p.setVelocity(velocity);
        p.setFallDistance(0f);
        noFallUntil.put(p.getUniqueId(), tick + 40);
        Fx.flight(p, velocity, f.age);
    }

    @SuppressWarnings("deprecation")
    private static boolean isGrounded(Player p) {
        return p.isOnGround();
    }

    // ======================================================================
    // GNIEW BURZY (Shift + LPM)
    // ======================================================================

    boolean tryStorm(Player p) {
        UUID id = p.getUniqueId();
        if (cooling(p, cdStorm, "Gniew Burzy")) {
            return false;
        }
        cdStorm.put(id, tick + settings.stormCooldownTicks);

        final Location center = p.getLocation();
        double r = settings.stormRadius;
        List<LivingEntity> targets = new ArrayList<>();
        for (Entity e : p.getNearbyEntities(r, r, r)) {
            if (e.getLocation().distanceSquared(center) > r * r) {
                continue;
            }
            if (isValidTarget(p, e, !settings.stormHitPassive)) {
                targets.add((LivingEntity) e);
            }
        }
        targets.sort(Comparator.comparingDouble(t -> t.getLocation().distanceSquared(center)));
        if (targets.size() > settings.stormMaxTargets) {
            targets = new ArrayList<>(targets.subList(0, settings.stormMaxTargets));
        }

        waves.add(new StormWave(id, center.getWorld(), center.clone(), targets,
                p.getLocation().add(0, 1.0, 0)));
        Fx.stormStart(center, r);
        return true;
    }

    private void tickWaves() {
        if (waves.isEmpty()) {
            return;
        }
        Iterator<StormWave> it = waves.iterator();
        while (it.hasNext()) {
            StormWave w = it.next();
            try {
                if (!advance(w)) {
                    it.remove();
                }
            } catch (RuntimeException ex) {
                plugin.getLogger().log(Level.WARNING, "Blad Gniewu Burzy", ex);
                it.remove();
            }
        }
    }

    /** Zwraca false, gdy fala sie skonczyla. */
    private boolean advance(StormWave w) {
        Player owner = Bukkit.getPlayer(w.owner);
        if (owner == null || !owner.isOnline() || owner.isDead()) {
            return false;
        }
        w.age++;
        double progress = Math.min(1.0, w.age / (double) STORM_RING_TICKS);
        Fx.ring(w.world, w.center.clone().add(0, 0.15, 0), settings.stormRadius * progress, 44);
        Fx.ring(w.world, w.center.clone().add(0, 1.0, 0), settings.stormRadius * progress * 0.8, 30);

        if (w.age % 2 == 0 && w.index < w.targets.size()) {
            LivingEntity t = w.targets.get(w.index++);
            if (t.getWorld().equals(w.world) && isValidTarget(owner, t, !settings.stormHitPassive)) {
                Location tl = t.getLocation().add(0, t.getHeight() * 0.5, 0);
                Fx.arc(w.world, w.last, tl);   // lancuch: gracz -> cel1 -> cel2 -> ...
                w.last = tl;
                strike(owner, t, settings.stormDamage, w.center.toVector(),
                        settings.stormKnockback, settings.stormKnockbackY);
            }
        }
        return !(w.age >= STORM_RING_TICKS && w.index >= w.targets.size());
    }

    // ======================================================================
    // zdarzenia graczy
    // ======================================================================

    void onQuit(Player p) {
        UUID id = p.getUniqueId();
        flights.remove(id);
        waves.removeIf(w -> w.owner.equals(id));
        lastMelee.remove(id);
        if (buffed.remove(id)) {
            stripBuffs(p);
        }
        ThrownHammer t = throwns.remove(id);
        if (t != null) {
            t.remove();
            clearPending(p);
            giveBack(p, t.item, t.slot);
        }
    }

    void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        UUID id = p.getUniqueId();
        flights.remove(id);
        waves.removeIf(w -> w.owner.equals(id));
        if (buffed.remove(id)) {
            stripBuffs(p);
        }
        ThrownHammer t = throwns.remove(id);
        if (t != null) {
            t.remove();
            clearPending(p);
            if (e.getKeepInventory()) {
                giveBack(p, t.item, t.slot);
            } else {
                e.getDrops().add(t.item); // mlot wypada razem z reszta lupu
            }
        }
    }

    // ======================================================================
    // proste struktury
    // ======================================================================

    private static final class Flight {
        final int max;
        int age;

        Flight(int max) {
            this.max = max;
        }
    }

    private static final class StormWave {
        final UUID owner;
        final World world;
        final Location center;
        final List<LivingEntity> targets;
        Location last;
        int age;
        int index;

        StormWave(UUID owner, World world, Location center, List<LivingEntity> targets, Location last) {
            this.owner = owner;
            this.world = world;
            this.center = center;
            this.targets = targets;
            this.last = last;
        }
    }
}
