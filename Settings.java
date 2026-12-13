package pl.boskimlot;

import org.bukkit.configuration.file.FileConfiguration;

/** Wartosci z config.yml (odswiezane przez /boskimlot reload). */
final class Settings {

    // przedmiot
    double attackDamage = 12.0;
    double attackSpeedModifier = -2.8;

    // uderzenie wrecz
    double meleeKnockback = 1.4;
    double meleeKnockbackY = 0.4;

    // rzut
    double throwDamage = 14.0;
    double throwRange = 24.0;
    double throwSpeed = 1.5;
    double throwKnockback = 1.2;
    double throwKnockbackY = 0.5;
    int throwCooldownTicks = 60;
    boolean throwHitPassive = true;

    // lot
    int flightTicks = 50;
    double flightSpeed = 1.1;
    double flightUpBias = 0.3;
    int flightCooldownTicks = 100;

    // Gniew Burzy
    double stormRadius = 7.0;
    double stormDamage = 12.0;
    int stormMaxTargets = 12;
    double stormKnockback = 0.9;
    double stormKnockbackY = 0.9;
    int stormCooldownTicks = 160;
    boolean stormHitPassive = false;

    boolean hitPlayers = true;

    void load(FileConfiguration c) {
        attackDamage = Math.max(0.0, c.getDouble("item.attack-damage", 12.0));
        attackSpeedModifier = c.getDouble("item.attack-speed-modifier", -2.8);

        meleeKnockback = Math.max(0.0, c.getDouble("melee.knockback", 1.4));
        meleeKnockbackY = c.getDouble("melee.knockback-vertical", 0.4);

        throwDamage = Math.max(0.0, c.getDouble("throw.damage", 14.0));
        throwRange = Math.max(2.0, c.getDouble("throw.range", 24.0));
        throwSpeed = Math.max(0.4, Math.min(3.0, c.getDouble("throw.speed", 1.5)));
        throwKnockback = Math.max(0.0, c.getDouble("throw.knockback", 1.2));
        throwKnockbackY = c.getDouble("throw.knockback-vertical", 0.5);
        throwCooldownTicks = ticks(c.getDouble("throw.cooldown-seconds", 3.0));
        throwHitPassive = c.getBoolean("throw.hit-passive-mobs", true);

        flightTicks = Math.max(1, c.getInt("flight.duration-ticks", 50));
        flightSpeed = Math.max(0.2, Math.min(3.0, c.getDouble("flight.speed", 1.1)));
        flightUpBias = c.getDouble("flight.up-bias", 0.3);
        flightCooldownTicks = ticks(c.getDouble("flight.cooldown-seconds", 5.0));

        stormRadius = Math.max(1.0, Math.min(32.0, c.getDouble("storm.radius", 7.0)));
        stormDamage = Math.max(0.0, c.getDouble("storm.damage", 12.0));
        stormMaxTargets = Math.max(1, c.getInt("storm.max-targets", 12));
        stormKnockback = Math.max(0.0, c.getDouble("storm.knockback", 0.9));
        stormKnockbackY = c.getDouble("storm.knockback-vertical", 0.9);
        stormCooldownTicks = ticks(c.getDouble("storm.cooldown-seconds", 8.0));
        stormHitPassive = c.getBoolean("storm.hit-passive-mobs", false);

        hitPlayers = c.getBoolean("pvp.hit-players", true);
    }

    private static int ticks(double seconds) {
        return (int) Math.max(0, Math.round(seconds * 20.0));
    }
}
