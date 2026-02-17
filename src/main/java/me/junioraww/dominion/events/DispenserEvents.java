package me.junioraww.dominion.events;

import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Dispenser;
import org.bukkit.block.data.Ageable;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Directional;
import org.bukkit.craftbukkit.block.CraftDispenser;
import org.bukkit.craftbukkit.block.data.CraftBlockData;
import org.bukkit.craftbukkit.inventory.CraftItemStack;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDispenseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class DispenserEvents implements Listener {

  private final JavaPlugin plugin;
  private final Random random = new Random();
  private final Map<Long, MiningTaskData> activeTasks = new ConcurrentHashMap<>();

  private static final int MAX_LOGS = 300;
  private static final int LEAF_RADIUS = 5;
  private static final double ANIM_RADIUS_SQ = 256.0;

  private static final Set<Material> MINING_TOOLS = EnumSet.of(
          Material.WOODEN_PICKAXE, Material.STONE_PICKAXE, Material.IRON_PICKAXE,
          Material.GOLDEN_PICKAXE, Material.DIAMOND_PICKAXE, Material.NETHERITE_PICKAXE,
          Material.WOODEN_AXE, Material.STONE_AXE, Material.IRON_AXE,
          Material.GOLDEN_AXE, Material.DIAMOND_AXE, Material.NETHERITE_AXE
  );

  private static final Set<Material> HOES = EnumSet.of(
          Material.WOODEN_HOE, Material.STONE_HOE, Material.IRON_HOE,
          Material.GOLDEN_HOE, Material.DIAMOND_HOE, Material.NETHERITE_HOE
  );

  private static final Set<Material> SAPLINGS = EnumSet.of(
          Material.OAK_SAPLING, Material.SPRUCE_SAPLING, Material.BIRCH_SAPLING,
          Material.JUNGLE_SAPLING, Material.ACACIA_SAPLING, Material.DARK_OAK_SAPLING,
          Material.CHERRY_SAPLING, Material.MANGROVE_PROPAGULE, Material.PALE_OAK_SAPLING,
          Material.AZALEA, Material.FLOWERING_AZALEA
  );

  private static final Set<Material> SOILS = EnumSet.of(
          Material.GRASS_BLOCK, Material.DIRT, Material.COARSE_DIRT,
          Material.PODZOL, Material.MYCELIUM, Material.MOSS_BLOCK,
          Material.MUD, Material.MUDDY_MANGROVE_ROOTS, Material.FARMLAND
  );

  private static final Map<Material, Material> CROP_SEEDS = new HashMap<>();
  static {
    CROP_SEEDS.put(Material.WHEAT, Material.WHEAT_SEEDS);
    CROP_SEEDS.put(Material.CARROTS, Material.CARROT);
    CROP_SEEDS.put(Material.POTATOES, Material.POTATO);
    CROP_SEEDS.put(Material.BEETROOTS, Material.BEETROOT_SEEDS);
    CROP_SEEDS.put(Material.NETHER_WART, Material.NETHER_WART);
  }

  public DispenserEvents(JavaPlugin plugin) {
    this.plugin = plugin;
    startGlobalEngine();
  }

  private void startGlobalEngine() {
    new BukkitRunnable() {
      @Override
      public void run() {
        if (activeTasks.isEmpty()) return;
        Iterator<Map.Entry<Long, MiningTaskData>> it = activeTasks.entrySet().iterator();
        while (it.hasNext()) {
          MiningTaskData data = it.next().getValue();
          if (!isTaskValid(data)) {
            sendCrackAnimation(data.target, 0.0f); // Сброс анимации
            it.remove();
            continue;
          }

          if (data.currentTick % 4 == 0) playHitEffects(data.target);

          float progress = (float) data.currentTick / data.totalTicks;
          int currentStage = (int) (progress * 9);

          if (currentStage != data.lastStage || data.currentTick == 0) {
            sendCrackAnimation(data.target, progress);
            data.lastStage = currentStage;
          }

          if (data.currentTick >= data.totalTicks) {
            finishMining(data);
            it.remove();
          } else {
            data.currentTick++;
          }
        }
      }
    }.runTaskTimer(plugin, 0L, 1L);
  }

  private Component specialKey = Component.keybind("h");

  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  public void onDispense(BlockDispenseEvent event) {
    ItemStack item = event.getItem();
    Material type = item.getType();
    Block dispenserBlock = event.getBlock();
    if (!(dispenserBlock.getBlockData() instanceof Directional directional)) return;
    Block targetBlock = dispenserBlock.getRelative(directional.getFacing());

    if (SAPLINGS.contains(type)) {
      if (targetBlock.getType() == Material.AIR && SOILS.contains(targetBlock.getRelative(BlockFace.DOWN).getType())) {
        event.setCancelled(true);
        Bukkit.getScheduler().runTask(plugin, () -> {
          if (consumeItem(dispenserBlock, type)) {
            targetBlock.setType(type);
            playPlaceEffects(targetBlock);
          }
        });
      }
      return;
    }

    Component name = ((Nameable) dispenserBlock.getState()).customName();
    boolean upgraded;
    if (name != null) upgraded = name.equals(PerformerCraft.getCustomName());
    else upgraded = false;

    if (!upgraded) return;

    if (HOES.contains(type)) {
      event.setCancelled(true);
      handleHoeAction(dispenserBlock, targetBlock, item);
      return;
    }

    if (MINING_TOOLS.contains(type)) {
      event.setCancelled(true);
      if (activeTasks.containsKey(dispenserBlock.getBlockKey())) return;

      Bukkit.getScheduler().runTask(plugin, () -> prepareMining(dispenserBlock, targetBlock, item));
    }
  }

  private void handleHoeAction(Block dispenserBlock, Block target, ItemStack hoe) {
    if (!(target.getBlockData() instanceof Ageable ageable)) return;
    if (ageable.getAge() < ageable.getMaximumAge()) return;

    Material cropType = target.getType();
    Material seedMaterial = CROP_SEEDS.get(cropType);
    if (seedMaterial == null) return;

    playBreakEffects(target, target.getBlockData());
    target.breakNaturally(hoe);

    Bukkit.getScheduler().runTaskLater(plugin, () -> {
      Collection<Entity> entities = target.getWorld().getNearbyEntities(target.getLocation().add(0.5, 0.5, 0.5), 1.5, 1.5, 1.5);
      boolean replanted = false;

      for (Entity entity : entities) {
        if (entity instanceof Item itemEntity) {
          ItemStack stack = itemEntity.getItemStack();
          if (stack.getType() == seedMaterial) {
            replanted = true;
            if (stack.getAmount() > 1) {
              stack.setAmount(stack.getAmount() - 1);
              itemEntity.setItemStack(stack);
            } else {
              entity.remove();
            }
            break;
          }
        }
      }

      if (replanted) {
        target.setType(cropType);
        Dispenser disp = (Dispenser) dispenserBlock.getState();
        int slot = getFuzzyToolSlot(disp.getInventory(), hoe);
        if (slot != -1) applyDamage(disp.getInventory(), slot, disp.getInventory().getItem(slot), 2 + random.nextInt(2));
      }
    }, 1L);
  }

  private void prepareMining(Block dispBlock, Block target, ItemStack tool) {
    if (target.getType().isAir() || target.getType().getHardness() < 0) return;
    Dispenser disp = (Dispenser) dispBlock.getState();
    int slot = getFuzzyToolSlot(disp.getInventory(), tool);
    if (slot == -1) return;
    int ticks = calculateSafeBreakTime(target, tool);
    activeTasks.put(dispBlock.getBlockKey(), new MiningTaskData(dispBlock, target, slot, ticks));
  }

  private void finishMining(MiningTaskData data) {
    sendCrackAnimation(data.target, 0.0f);
    Dispenser disp = (Dispenser) data.dispenser.getState();
    ItemStack tool = disp.getInventory().getItem(data.slot);
    if (tool == null) return;

    if (Tag.LOGS.isTagged(data.target.getType())) {
      breakTree(data.target, disp, data.slot);
    } else {
      playBreakEffects(data.target, data.target.getBlockData());
      data.target.breakNaturally(tool);
      applyDamage(disp.getInventory(), data.slot, tool, 2 + random.nextInt(2));
    }
  }

  private void breakTree(Block startBlock, Dispenser dispenser, int slot) {
    Inventory inv = dispenser.getInventory();
    Material treeType = startBlock.getType();
    Set<Long> visited = new HashSet<>();
    List<Block> logs = new ArrayList<>();
    Queue<Block> queue = new LinkedList<>();

    queue.add(startBlock);
    visited.add(startBlock.getBlockKey());

    while (!queue.isEmpty() && logs.size() < MAX_LOGS) {
      Block curr = queue.poll();
      logs.add(curr);
      for (int x = -1; x <= 1; x++) {
        for (int y = -1; y <= 1; y++) {
          for (int z = -1; z <= 1; z++) {
            Block rel = curr.getRelative(x, y, z);
            if (rel.getType() == treeType && !visited.contains(rel.getBlockKey())) {
              visited.add(rel.getBlockKey());
              queue.add(rel);
            }
          }
        }
      }
    }

    ItemStack tool = inv.getItem(slot);
    int broken = 0;
    for (Block log : logs) {
      playBreakEffects(log, log.getBlockData());
      log.breakNaturally(tool);
      cleanUpLeaves(log);
      broken++;
    }
    if (broken > 0 && tool != null) {
      applyDamage(inv, slot, tool, broken * (2 + random.nextInt(2)));
    }
  }

  private void cleanUpLeaves(Block logBlock) {
    for (int x = -LEAF_RADIUS; x <= LEAF_RADIUS; x++) {
      for (int y = -LEAF_RADIUS; y <= LEAF_RADIUS; y++) {
        for (int z = -LEAF_RADIUS; z <= LEAF_RADIUS; z++) {
          Block leaf = logBlock.getRelative(x, y, z);
          if (Tag.LEAVES.isTagged(leaf.getType())) leaf.breakNaturally();
        }
      }
    }
  }

  private boolean isTaskValid(MiningTaskData data) {
    if (data.dispenser.getType() != Material.DISPENSER) return false;
    if (data.target.getType().isAir()) return false;
    Dispenser disp = (Dispenser) data.dispenser.getState();
    ItemStack tool = disp.getInventory().getItem(data.slot);
    return tool != null && !tool.getType().isAir();
  }

  private void sendCrackAnimation(Block block, float progress) {
    Location loc = block.getLocation();
    World world = loc.getWorld();
    if (world == null) return;

    for (Player p : world.getPlayers()) {
      if (p.getLocation().distanceSquared(loc) < ANIM_RADIUS_SQ) {
        p.sendBlockDamage(loc, progress);
      }
    }
  }

  private void playHitEffects(Block b) {
    Location c = b.getLocation().add(0.5, 0.5, 0.5);
    b.getWorld().playSound(c, b.getBlockData().getSoundGroup().getHitSound(), 0.5f, 0.8f);
    b.getWorld().spawnParticle(Particle.BLOCK, c, 8, 0.2, 0.2, 0.2, b.getBlockData());
  }

  private void playBreakEffects(Block b, BlockData data) {
    Location c = b.getLocation().add(0.5, 0.5, 0.5);
    b.getWorld().playSound(c, data.getSoundGroup().getBreakSound(), 1.0f, 0.8f);
    b.getWorld().spawnParticle(Particle.BLOCK, c, 45, 0.3, 0.3, 0.3, data);
  }

  private void playPlaceEffects(Block b) {
    b.getWorld().playSound(b.getLocation(), b.getBlockData().getSoundGroup().getPlaceSound(), 1.0f, 1.0f);
  }

  private void applyDamage(Inventory inv, int slot, ItemStack tool, int amount) {
    if (tool == null || !(tool.getItemMeta() instanceof Damageable meta)) return;
    int unbreaking = tool.getEnchantmentLevel(Enchantment.UNBREAKING);
    int finalDmg = 0;
    for (int i = 0; i < amount; i++) {
      if (unbreaking == 0 || random.nextInt(unbreaking + 1) == 0) finalDmg++;
    }
    int newDmg = meta.getDamage() + finalDmg;
    if (newDmg >= tool.getType().getMaxDurability()) {
      inv.setItem(slot, null);
      inv.getLocation().getWorld().playSound(inv.getLocation(), Sound.ENTITY_ITEM_BREAK, 1f, 1f);
    } else {
      meta.setDamage(newDmg);
      tool.setItemMeta(meta);
      inv.setItem(slot, tool);
    }
  }

  private int calculateSafeBreakTime(Block block, ItemStack tool) {
    try {
      net.minecraft.world.item.ItemStack nmsStack = CraftItemStack.asNMSCopy(tool);
      net.minecraft.world.level.block.state.BlockState nmsBlock = ((CraftBlockData) block.getBlockData()).getState();
      float speed = nmsStack.getDestroySpeed(nmsBlock);
      if (speed > 1.0f) {
        int eff = tool.getEnchantmentLevel(Enchantment.EFFICIENCY);
        if (eff > 0) speed += (eff * eff) + 1;
      }
      float hardness = block.getType().getHardness();
      if (hardness <= 0) return 1;
      float dmg = speed / hardness / (speed > 1.0f ? 30f : 100f);
      return Math.min((int) Math.ceil(1.0f / dmg), 1200);
    } catch (Exception e) { return 40; }
  }

  private boolean consumeItem(Block dispenserBlock, Material mat) {
    Dispenser disp = (Dispenser) dispenserBlock.getState();
    Inventory inv = disp.getInventory();
    int slot = inv.first(mat);
    if (slot != -1) {
      ItemStack is = inv.getItem(slot);
      if (is != null) {
        is.setAmount(is.getAmount() - 1);
        inv.setItem(slot, is);
        return true;
      }
    }
    return false;
  }

  private int getFuzzyToolSlot(Inventory inv, ItemStack target) {
    for (int i = 0; i < inv.getSize(); i++) {
      ItemStack item = inv.getItem(i);
      if (item != null && item.getType() == target.getType()) return i;
    }
    return -1;
  }

  private static class MiningTaskData {
    Block dispenser, target;
    int slot, totalTicks, currentTick = 0;
    int lastStage = -1; // поле для оптимизации пакетов
    MiningTaskData(Block d, Block t, int s, int tt) {
      this.dispenser = d; this.target = t; this.slot = s; this.totalTicks = tt;
    }
  }
}