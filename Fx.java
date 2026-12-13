package pl.boskimlot;

import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.concurrent.ThreadLocalRandom;

/** Efekty wizualne i dzwiekowe (niebieskie pioruny, iskry, pierscienie). */
final class Fx {

    private static final Particle.DustOptions BLUE = new Particle.DustOptions(Color.fromRGB(60, 160, 255), 1.6f);
    private static final Particle.DustOptions CYAN = new Particle.DustOptions(Color.fromRGB(110, 230, 255), 1.3f);

    private Fx() {
    }

    // ---------- podstawowe klocki ----------

    static void dust(World w, Location l, int count, double spread) {
        w.spawnParticle(Particle.DUST, l, count, spread, spread, spread, 0.0, BLUE);
        w.spawnParticle(Particle.DUST, l, Math.max(1, count / 2), spread, spread, spread, 0.0, CYAN);
    }

    static void sparks(World w, Location l, int count, double spread) {
        w.spawnParticle(Particle.ELECTRIC_SPARK, l, count, spread, spread, spread, 0.2);
        w.spawnParticle(Particle.SOUL_FIRE_FLAME, l, Math.max(1, count / 3),
                spread * 0.6, spread * 0.6, spread * 0.6, 0.02);
    }

    /** Pozioma obwodka z czasteczek. */
    static void ring(World w, Location c, double radius, int points) {
        for (int i = 0; i < points; i++) {
            double a = 2.0 * Math.PI * i / points;
            Location p = c.clone().add(Math.cos(a) * radius, 0.0, Math.sin(a) * radius);
            w.spawnParticle(Particle.DUST, p, 1, 0, 0, 0, 0.0, i % 2 == 0 ? BLUE : CYAN);
            if (i % 4 == 0) {
                w.spawnParticle(Particle.ELECTRIC_SPARK, p, 1, 0.05, 0.05, 0.05, 0.1);
            }
        }
    }

    /** Obwodka prostopadla do kierunku lotu. */
    static void ringFacing(World w, Location c, Vector dir, double radius, int points) {
        Vector d = dir.clone().normalize();
        Vector u = d.clone().crossProduct(new Vector(0, 1, 0));
        if (u.lengthSquared() < 1.0E-4) {
            u = new Vector(1, 0, 0);
        }
        u.normalize();
        Vector v = d.clone().crossProduct(u).normalize();
        for (int i = 0; i < points; i++) {
            double a = 2.0 * Math.PI * i / points;
            Vector off = u.clone().multiply(Math.cos(a) * radius).add(v.clone().multiply(Math.sin(a) * radius));
            Location p = c.clone().add(off);
            w.spawnParticle(Particle.DUST, p, 1, 0, 0, 0, 0.0, i % 2 == 0 ? BLUE : CYAN);
            if (i % 3 == 0) {
                w.spawnParticle(Particle.ELECTRIC_SPARK, p, 1, 0.03, 0.03, 0.03, 0.05);
            }
        }
    }

    /** Postrzepiony luk blyskawicy miedzy dwoma punktami. */
    static void arc(World w, Location from, Location to) {
        Vector d = to.toVector().subtract(from.toVector());
        double len = d.length();
        if (len < 0.05) {
            return;
        }
        int steps = Math.max(2, (int) Math.ceil(len / 0.35));
        Vector step = d.clone().multiply(1.0 / steps);
        ThreadLocalRandom r = ThreadLocalRandom.current();
        for (int i = 0; i <= steps; i++) {
            Location p = from.clone().add(step.clone().multiply(i));
            if (i != 0 && i != steps) {
                p.add(r.nextDouble(-0.2, 0.2), r.nextDouble(-0.2, 0.2), r.nextDouble(-0.2, 0.2));
            }
            w.spawnParticle(Particle.DUST, p, 2, 0.03, 0.03, 0.03, 0.0, CYAN);
            w.spawnParticle(Particle.ELECTRIC_SPARK, p, 1, 0.02, 0.02, 0.02, 0.05);
        }
    }

    private static void sound(World w, Location l, Sound s, float vol, float pitch) {
        w.playSound(l, s, SoundCategory.PLAYERS, vol, pitch);
    }

    // ---------- gotowe efekty ----------

    /** Uderzenie w cel: wizualny piorun (bez obrazen), iskry, okrag, grzmot. */
    static void impact(LivingEntity target) {
        Location base = target.getLocation();
        Location mid = base.clone().add(0, target.getHeight() / 2.0, 0);
        burst(base, mid);
    }

    static void burst(Location base, Location mid) {
        World w = base.getWorld();
        w.strikeLightningEffect(base);
        dust(w, mid, 26, 0.5);
        sparks(w, mid, 20, 0.5);
        ring(w, base.clone().add(0, 0.1, 0), 1.4, 28);
        ring(w, mid, 0.9, 18);
        sound(w, mid, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 1.2f, 1.2f);
        sound(w, mid, Sound.ITEM_TRIDENT_THUNDER, 1.0f, 1.0f);
    }

    static void blockImpact(Location l) {
        burst(l, l);
    }

    static void throwStart(Player p) {
        Location l = p.getLocation();
        World w = p.getWorld();
        sound(w, l, Sound.ITEM_TRIDENT_THROW, 1.2f, 0.7f);
        sound(w, l, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.7f, 1.6f);
        sparks(w, l.clone().add(0, 1.2, 0), 12, 0.4);
    }

    static void hammerTrail(Location l, int age) {
        World w = l.getWorld();
        dust(w, l, 5, 0.2);
        sparks(w, l, 3, 0.15);
        if (age % 5 == 0) {
            sound(w, l, Sound.ITEM_ELYTRA_FLYING, 0.5f, 1.6f);
        }
    }

    static void catchHammer(Player p) {
        Location chest = p.getLocation().add(0, 1.2, 0);
        World w = p.getWorld();
        sound(w, chest, Sound.ITEM_TRIDENT_RETURN, 1.0f, 1.0f);
        sound(w, chest, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.6f, 1.8f);
        dust(w, chest, 18, 0.4);
        sparks(w, chest, 14, 0.4);
        ring(w, chest, 0.9, 18);
    }

    static void flightStart(Player p) {
        Location l = p.getLocation();
        World w = p.getWorld();
        w.strikeLightningEffect(l);
        sound(w, l, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1.5f, 1.3f);
        sound(w, l, Sound.ITEM_TRIDENT_RIPTIDE_3, 1.2f, 1.0f);
        ring(w, l.clone().add(0, 0.2, 0), 1.6, 28);
    }

    static void flight(Player p, Vector velocity, int age) {
        World w = p.getWorld();
        Vector dir = velocity.clone().normalize();
        Location body = p.getLocation().add(0, 1.0, 0);
        Location trail = body.clone().subtract(dir.clone().multiply(1.1));
        dust(w, trail, 10, 0.35);
        sparks(w, trail, 6, 0.3);
        if (age % 2 == 0) {
            ringFacing(w, body.clone().subtract(dir.clone().multiply(0.7)), dir, 1.0, 16);
        }
        if (age % 6 == 0) {
            sound(w, body, Sound.ENTITY_PLAYER_SPLASH_HIGH_SPEED, 0.7f, 1.6f);
            sound(w, body, Sound.ITEM_ELYTRA_FLYING, 0.6f, 1.4f);
        }
        if (age % 15 == 0) {
            sound(w, body, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.6f, 1.9f);
        }
    }

    static void flightEnd(Player p) {
        Location l = p.getLocation().add(0, 1.0, 0);
        World w = p.getWorld();
        sound(w, l, Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 0.8f, 1.4f);
        dust(w, l, 20, 0.5);
        sparks(w, l, 12, 0.5);
    }

    static void stormStart(Location center, double radius) {
        World w = center.getWorld();
        sound(w, center, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 3.0f, 0.7f);
        sound(w, center, Sound.ITEM_TRIDENT_THUNDER, 2.0f, 0.6f);
        // kilka dekoracyjnych piorunow na obrzezach kregu
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double offset = r.nextDouble(0, Math.PI * 2);
        for (int i = 0; i < 3; i++) {
            double a = offset + i * (Math.PI * 2 / 3);
            w.strikeLightningEffect(center.clone().add(Math.cos(a) * radius * 0.85, 0, Math.sin(a) * radius * 0.85));
        }
    }
}
