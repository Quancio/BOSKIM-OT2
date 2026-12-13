package pl.boskimlot;

import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Jeden rzucony mlot: widoczny ItemDisplay + logika lotu "tam" i powrotu.
 * Zyje wylacznie w HammerManager (jeden globalny task), nie ma wlasnych taskow.
 */
final class ThrownHammer {

    private static final float SCALE = 2.2f;
    /** Bezpiecznik: po tylu tickach mlot wraca na sile. */
    private static final int MAX_AGE = 400;

    final UUID ownerId;
    /** Oryginalny przedmiot (z PDC) - zwracany graczowi na koncu. */
    final ItemStack item;
    /** Slot ekwipunku, z ktorego rzucono (0-8 pasek, 40 = druga reka). */
    final int slot;

    private final HammerManager manager;
    private final Settings settings;
    private final World world;
    private final Vector pos;
    private final Vector previous;
    private final Set<UUID> hit = new HashSet<>();
    private final ItemDisplay display;

    private Vector dir;
    private boolean returning;
    private int age;
    private double travelled;
    private float spin;

    ThrownHammer(HammerManager manager, Settings settings, Player owner, ItemStack item, int slot) {
        this.manager = manager;
        this.settings = settings;
        this.ownerId = owner.getUniqueId();
        this.item = item;
        this.slot = slot;
        this.world = owner.getWorld();

        Location eye = owner.getEyeLocation();
        this.dir = eye.getDirection().normalize();
        this.pos = eye.toVector().add(dir.clone().multiply(0.7)).subtract(new Vector(0, 0.3, 0));
        this.previous = pos.clone();

        Location start = pos.toLocation(world);
        start.setDirection(dir);
        start.setPitch(0f);

        final ItemStack shown = item.clone();
        this.display = world.spawn(start, ItemDisplay.class, d -> {
            d.setItemStack(shown);
            d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            d.setBillboard(Display.Billboard.FIXED);
            d.setPersistent(false);          // nigdy nie zapisuje sie na dysk => brak "sierot" po crashu
            d.setInvulnerable(true);
            d.setViewRange(2.0f);
            d.setBrightness(new Display.Brightness(15, 15));
            d.setTeleportDuration(1);        // plynny ruch miedzy tickami
            d.setTransformation(transformation(0f));
            d.setInterpolationDuration(1);
        });
    }

    private static Transformation transformation(float angle) {
        return new Transformation(
                new Vector3f(),
                new Quaternionf().rotateZ(angle),
                new Vector3f(SCALE),
                new Quaternionf());
    }

    Location location() {
        return pos.toLocation(world);
    }

    /** Usuwa widoczny byt. Bezpieczne do wielokrotnego wywolania. */
    void remove() {
        if (display != null) {
            display.remove();
        }
    }

    /** Jeden tick lotu. Zwraca true, gdy mlot ma zostac zakonczony (wraca do gracza). */
    boolean step(Player owner) {
        if (!display.isValid() || !owner.getWorld().equals(world)) {
            return true;
        }
        if (++age > MAX_AGE) {
            return true;
        }
        previous.copy(pos);
        double speed = settings.throwSpeed;

        if (!returning) {
            double move = speed;
            boolean blocked = false;
            RayTraceResult ray = world.rayTraceBlocks(pos.toLocation(world), dir, speed + 0.3,
                    FluidCollisionMode.NEVER, true);
            if (ray != null) {
                move = Math.max(0.0, Math.min(speed, ray.getHitPosition().distance(pos) - 0.15));
                blocked = true;
            }
            pos.add(dir.clone().multiply(move));
            travelled += move;
            sweep(owner);
            if (blocked || travelled >= settings.throwRange) {
                beginReturn(blocked);
            }
        } else {
            Vector target = owner.getLocation().toVector().add(new Vector(0, 1.1, 0));
            Vector toOwner = target.subtract(pos);
            double dist = toOwner.length();
            if (dist <= speed + 0.8 || dist > 96.0) {
                return true; // zlapany
            }
            dir = toOwner.multiply(1.0 / dist);
            pos.add(dir.clone().multiply(speed * 1.2));
            sweep(owner);
        }

        animate();
        return false;
    }

    private void beginReturn(boolean blocked) {
        returning = true;
        hit.clear(); // w drodze powrotnej moze razic ponownie
        if (blocked) {
            Fx.blockImpact(pos.toLocation(world));
        }
    }

    /** Razi wszystkie cele na odcinku previous -> pos. */
    private void sweep(Player owner) {
        BoundingBox box = BoundingBox.of(previous, pos).expand(0.8);
        for (Entity e : world.getNearbyEntities(box)) {
            if (!(e instanceof LivingEntity living)) {
                continue;
            }
            if (hit.contains(e.getUniqueId())) {
                continue;
            }
            if (!manager.isValidTarget(owner, e, !settings.throwHitPassive)) {
                continue;
            }
            hit.add(e.getUniqueId());
            manager.strike(owner, living, settings.throwDamage, pos.clone(),
                    settings.throwKnockback, settings.throwKnockbackY);
        }
    }

    private void animate() {
        spin = (spin + 0.6f) % (float) (Math.PI * 2.0);
        Location l = pos.toLocation(world);
        l.setDirection(dir);
        l.setPitch(0f);
        display.teleport(l);
        display.setTransformation(transformation(spin));
        display.setInterpolationDelay(0);
        display.setInterpolationDuration(1);
        Fx.hammerTrail(l, age);
    }
}
