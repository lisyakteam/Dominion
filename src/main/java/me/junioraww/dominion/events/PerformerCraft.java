package me.junioraww.dominion.events;

import me.junioraww.dominion.Main;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.recipe.CraftingBookCategory;

import java.util.List;

public class PerformerCraft implements Listener {
  static NamespacedKey type;
  private static final MiniMessage MM = MiniMessage.miniMessage();

  private static final Component customName =
          MM.deserialize("<!i>Исполнитель").append(Component.keybind(""));
  public static Component getCustomName() {
    return customName;
  }

  private static void addRecipe(Main plugin) {
    var key = new NamespacedKey(plugin, "performer");

    ItemStack result = new ItemStack(Material.DISPENSER, 1);

    ItemMeta meta = result.getItemMeta();
    meta.customName(customName);
    meta.lore(List.of(MM.deserialize("<!i><gold>Улучшенный раздатчик")));

    result.setItemMeta(meta);

    ShapedRecipe recipe = new ShapedRecipe(key, result);
    recipe.shape("xxx",
                 "xox",
                 "xnx");
    recipe.setIngredient('o', Material.BOW);
    recipe.setIngredient('n', Material.NETHERITE_INGOT);
    recipe.setIngredient('x', Material.ANDESITE);
    recipe.setCategory(CraftingBookCategory.REDSTONE);

    Bukkit.removeRecipe(key);
    Bukkit.addRecipe(recipe);
  }

  public static void init(Main plugin) {
    type = new NamespacedKey(plugin, "dominion");

    addRecipe(plugin);
  }
}
