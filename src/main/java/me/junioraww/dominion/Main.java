package me.junioraww.dominion;

import me.junioraww.dominion.events.DispenserEvents;
import me.junioraww.dominion.events.PerformerCraft;
import me.junioraww.dominion.events.TileEntityEvents;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

public final class Main extends JavaPlugin implements Listener {
    private static Main plugin;
    public static Main getPlugin() { return plugin; }

    @Override
    public void onEnable() {
        plugin = this;

      getServer().getPluginManager().registerEvents(new DispenserEvents(this), this);
      //getServer().getPluginManager().registerEvents(new TileEntityEvents(), this);

      PerformerCraft.init(this);
    }

    @Override
    public void onDisable() {
        plugin = null;
    }
}
