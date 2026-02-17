package me.junioraww.dominion.events;

import me.junioraww.dominion.Main;
import net.kyori.adventure.text.Component;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Dispenser;
import org.bukkit.craftbukkit.block.CraftBlock;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPhysicsEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.jetbrains.annotations.NotNull;

import java.util.List;

public class TileEntityEvents implements Listener {
  private void show(Block block, Particle particle) {
    block.getWorld().spawnParticle(particle,
            block.getLocation().clone().add(0.5, 1.5, 0.5),
            1, 0.1, 0.1, 0.1, 0);
  }

  @EventHandler
  public void redstone(BlockPhysicsEvent event) {
    Block block = event.getBlock();

    if (event.getSourceBlock().getType().equals(Material.SLIME_BLOCK)) {

      //show(block, Particle.HAPPY_VILLAGER);
      //show(event.getSourceBlock(), Particle.CLOUD);
    }
  }

  @EventHandler
  public void onExtend(BlockPistonExtendEvent event) {
    handleList(event.getBlocks(), event.getDirection(), event.getBlock().getWorld());
  }

  @EventHandler
  public void onRetract(BlockPistonRetractEvent event) {
    handleList(event.getBlocks(), event.getDirection(), event.getBlock().getWorld());
  }


  private void handleList(List<Block> blocks, BlockFace dir, World world) {
    blocks.forEach(b -> {
      if (b.getType().equals(Material.SLIME_BLOCK) || b.getType().equals(Material.HONEY_BLOCK)) {
        int x = b.getX();
        int y = b.getY();
        int z = b.getZ();
        if (dir.getModX() == 0) {
          moveTileEntities(world.getBlockAt(x + 1, y, z), dir);
          moveTileEntities(world.getBlockAt(x - 1, y, z), dir);
        }
        if (dir.getModY() == 0) {
          moveTileEntities(world.getBlockAt(x, y + 1, z), dir);
          moveTileEntities(world.getBlockAt(x, y - 1, z), dir);
        }
        if (dir.getModZ() == 0) {
          moveTileEntities(world.getBlockAt(x, y, z + 1), dir);
          moveTileEntities(world.getBlockAt(x, y, z - 1), dir);
        }
      }
    });
  }

  private void moveTileEntities(@NotNull Block blockAt, BlockFace dir) {
    if (blockAt.getType().equals(Material.DISPENSER)) {
      Bukkit.getScheduler().runTask(Main.getPlugin(), task -> {
        var data = blockAt.getState();
        var block = blockAt.getWorld().getBlockAt(
                blockAt.getX() + dir.getModX(),
                blockAt.getY() + dir.getModY(),
                blockAt.getZ() + dir.getModZ()
        );
        var dispenser = (Dispenser) data;
        var to = (Dispenser) block.getState();

        to.customName(dispenser.customName());
        to.getInventory().setContents(dispenser.getInventory().getContents());
        to.setBlockData(dispenser.getBlockData());

        blockAt.setType(Material.AIR);
      });
    }
  }
}