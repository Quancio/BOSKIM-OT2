package pl.boskimlot;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class BoskiMlotPlugin extends JavaPlugin implements TabExecutor {

    private Settings settings;
    private HammerItem hammerItem;
    private HammerManager manager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        settings = new Settings();
        settings.load(getConfig());

        hammerItem = new HammerItem(this, settings);
        manager = new HammerManager(this, hammerItem, settings);
        getServer().getPluginManager().registerEvents(new HammerListener(hammerItem, manager), this);

        PluginCommand cmd = getCommand("boskimlot");
        if (cmd != null) {
            cmd.setExecutor(this);
            cmd.setTabCompleter(this);
        }
        manager.start();
        getLogger().info("BoskiMlot wlaczony. Piorun gotowy.");
    }

    @Override
    public void onDisable() {
        if (manager != null) {
            manager.shutdown(); // zwraca mloty, usuwa wyswietlacze, zdejmuje efekty
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length >= 1 && args[0].equalsIgnoreCase("reload")) {
            if (!sender.hasPermission("boskimlot.reload")) {
                sender.sendMessage(Component.text("Brak uprawnień.", NamedTextColor.RED));
                return true;
            }
            reloadConfig();
            settings.load(getConfig());
            sender.sendMessage(Component.text("Konfiguracja BoskiMlot przeładowana.", NamedTextColor.GREEN));
            return true;
        }

        Player target;
        if (args.length >= 1) {
            if (!sender.hasPermission("boskimlot.give.others")) {
                sender.sendMessage(Component.text("Brak uprawnień, by dać młot innemu graczowi.", NamedTextColor.RED));
                return true;
            }
            target = Bukkit.getPlayerExact(args[0]);
            if (target == null) {
                sender.sendMessage(Component.text("Nie ma takiego gracza online: " + args[0], NamedTextColor.RED));
                return true;
            }
        } else if (sender instanceof Player self) {
            target = self;
        } else {
            sender.sendMessage(Component.text("Z konsoli użyj: /boskimlot <gracz>", NamedTextColor.RED));
            return true;
        }

        ItemStack hammer = hammerItem.create();
        for (ItemStack left : target.getInventory().addItem(hammer).values()) {
            target.getWorld().dropItemNaturally(target.getLocation(), left);
        }
        target.sendMessage(Component.text("Otrzymałeś BOSKI MŁOT. Niech błyska!", NamedTextColor.AQUA));
        if (sender != target) {
            sender.sendMessage(Component.text("Dano BOSKI MŁOT graczowi " + target.getName() + ".", NamedTextColor.GREEN));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            if (sender.hasPermission("boskimlot.reload") && "reload".startsWith(prefix)) {
                out.add("reload");
            }
            if (sender.hasPermission("boskimlot.give.others")) {
                for (Player p : Bukkit.getOnlinePlayers()) {
                    if (p.getName().toLowerCase(Locale.ROOT).startsWith(prefix)) {
                        out.add(p.getName());
                    }
                }
            }
        }
        return out;
    }
}
