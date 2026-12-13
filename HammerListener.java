package pl.boskimlot;

import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

final class HammerListener implements Listener {

    private final HammerItem hammerItem;
    private final HammerManager manager;

    HammerListener(HammerItem hammerItem, HammerManager manager) {
        this.hammerItem = hammerItem;
        this.manager = manager;
    }

    /** PPM = rzut, Shift+PPM = lot, Shift+LPM = Gniew Burzy. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent e) {
        Action action = e.getAction();
        if (action == Action.PHYSICAL) {
            return;
        }
        ItemStack used = e.getItem();
        EquipmentSlot hand = e.getHand();
        if (hand == null || !hammerItem.isHammer(used)) {
            return;
        }
        Player p = e.getPlayer();
        if (!p.hasPermission("boskimlot.use")) {
            return;
        }
        boolean sneaking = p.isSneaking();

        if (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK) {
            // zwykly PPM na skrzynce/drzwiach/itp. ma dzialac wanilowo
            if (action == Action.RIGHT_CLICK_BLOCK && !sneaking
                    && e.getClickedBlock() != null && e.getClickedBlock().getType().isInteractable()) {
                return;
            }
            e.setCancelled(true); // bez lupania kory, stawiania itp. siekiera
            if (sneaking) {
                manager.tryFlight(p);
            } else {
                manager.tryThrow(p, hand);
            }
        } else if (action == Action.LEFT_CLICK_AIR || action == Action.LEFT_CLICK_BLOCK) {
            if (hand != EquipmentSlot.HAND || !sneaking) {
                return;
            }
            if (manager.tryStorm(p)) {
                e.setCancelled(true); // nie niszcz bloku, gdy odpalono zdolnosc
            }
        }
    }

    /** Efekty uderzenia wrecz (piorun, odrzut). Obrazenia daje atrybut przedmiotu. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMelee(EntityDamageByEntityEvent e) {
        if (manager.isSuppressed()) {
            return;
        }
        if (e.getCause() != EntityDamageEvent.DamageCause.ENTITY_ATTACK) {
            return;
        }
        if (!(e.getDamager() instanceof Player p) || !(e.getEntity() instanceof LivingEntity target)) {
            return;
        }
        if (target instanceof ArmorStand) {
            return;
        }
        if (!hammerItem.isHammer(p.getInventory().getItemInMainHand())) {
            return;
        }
        manager.onMelee(p, target, e.getFinalDamage());
    }

    /** Brak obrazen od upadku, gdy gracz trzyma mlot (lub tuz po locie). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFall(EntityDamageEvent e) {
        if (e.getCause() == EntityDamageEvent.DamageCause.FALL
                && e.getEntity() instanceof Player p
                && manager.preventsFall(p)) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        manager.recoverPending(e.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        manager.onQuit(e.getPlayer());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        manager.onDeath(e);
    }
}
