package pl.boskimlot;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.List;

/** Tworzenie i rozpoznawanie przedmiotu BOSKI MLOT. */
public final class HammerItem {

    /** Wartosc custom_model_data - ta sama liczba musi byc w Resource Packu. */
    public static final int CUSTOM_MODEL_DATA = 1001;
    /** Sekretny identyfikator w PersistentDataContainer (nazwa w kowadle go nie podrobi). */
    public static final String ID = "boski_mlot_v1";
    /** Bazowy przedmiot (nadpisywany w Resource Packu pod custom_model_data). */
    public static final Material BASE_MATERIAL = Material.NETHERITE_AXE;

    private static final TextColor LIGHT_BLUE = TextColor.color(0x55CCFF);

    private final NamespacedKey idKey;
    private final NamespacedKey damageKey;
    private final NamespacedKey speedKey;
    private final Settings settings;

    public HammerItem(Plugin plugin, Settings settings) {
        this.idKey = new NamespacedKey(plugin, "hammer_id");
        this.damageKey = new NamespacedKey(plugin, "hammer_attack_damage");
        this.speedKey = new NamespacedKey(plugin, "hammer_attack_speed");
        this.settings = settings;
    }

    public ItemStack create() {
        ItemStack stack = new ItemStack(BASE_MATERIAL);
        ItemMeta meta = stack.getItemMeta();

        // Nazwa: pogrubiony jasnoniebieski, bez kursywy
        meta.displayName(Component.text("BOSKI MŁOT", LIGHT_BLUE, TextDecoration.BOLD)
                .decoration(TextDecoration.ITALIC, false));
        meta.lore(buildLore());

        // Niezniszczalny + ukryte flagi + poswiata
        meta.setUnbreakable(true);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_UNBREAKABLE);
        meta.setEnchantmentGlintOverride(true);

        // CustomModelData = 1001 (komponent custom_model_data, float[0])
        CustomModelDataComponent cmd = meta.getCustomModelDataComponent();
        cmd.setFloats(List.of((float) CUSTOM_MODEL_DATA));
        meta.setCustomModelDataComponent(cmd);

        // Atrybuty (zastepuja domyslne atrybuty siekiery)
        meta.addAttributeModifier(Attribute.ATTACK_DAMAGE, new AttributeModifier(
                damageKey, settings.attackDamage, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));
        meta.addAttributeModifier(Attribute.ATTACK_SPEED, new AttributeModifier(
                speedKey, settings.attackSpeedModifier, AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND));

        // Unikalny identyfikator
        meta.getPersistentDataContainer().set(idKey, PersistentDataType.STRING, ID);

        stack.setItemMeta(meta);
        return stack;
    }

    public boolean isHammer(ItemStack stack) {
        if (stack == null || stack.getType() != BASE_MATERIAL || !stack.hasItemMeta()) {
            return false;
        }
        String value = stack.getItemMeta().getPersistentDataContainer().get(idKey, PersistentDataType.STRING);
        return ID.equals(value);
    }

    private List<Component> buildLore() {
        return List.of(
                line("Młot wykuty w sercu burzy.", NamedTextColor.GRAY),
                Component.empty(),
                line("W dłoni (dowolnej):", LIGHT_BLUE),
                line("  • Szybkość II, Siła II, Odporność I", NamedTextColor.GRAY),
                line("  • Odporność na ogień", NamedTextColor.GRAY),
                line("  • Brak obrażeń od upadku", NamedTextColor.GRAY),
                Component.empty(),
                line("Zdolności:", LIGHT_BLUE),
                line("  » Uderzenie – piorun i potężny odrzut", NamedTextColor.AQUA),
                line("  » Shift + PPM – Lot Burzy", NamedTextColor.AQUA),
                line("  » PPM – Rzut (młot wraca do ręki)", NamedTextColor.AQUA),
                line("  » Shift + LPM – Gniew Burzy", NamedTextColor.AQUA),
                Component.empty(),
                line("Niezniszczalny", NamedTextColor.DARK_AQUA));
    }

    private static Component line(String text, TextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }
}
