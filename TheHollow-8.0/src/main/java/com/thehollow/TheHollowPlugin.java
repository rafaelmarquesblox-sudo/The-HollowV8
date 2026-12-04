package com.thehollow;

import com.thehollow.ai.HollowBrain;
import com.thehollow.commands.HollowCommand;
import com.thehollow.events.PlayerListener;
import com.thehollow.managers.BookManager;
import com.thehollow.managers.PlayerData;
import com.thehollow.managers.PlayerDataManager;
import com.thehollow.managers.WorldAnomalyManager;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

public class TheHollowPlugin extends JavaPlugin {
    private PlayerDataManager dataManager;
    private BookManager bookManager;
    private HollowBrain brain;
    private WorldAnomalyManager anomalyManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.dataManager = new PlayerDataManager(this);
        this.bookManager = new BookManager();
        this.brain = new HollowBrain(this);
        this.anomalyManager = new WorldAnomalyManager(this, this.bookManager, this.brain);

        getServer().getPluginManager().registerEvents(
            new PlayerListener(this, this.dataManager, this.anomalyManager, this.brain),
            this
        );

        HollowCommand cmd = new HollowCommand(this, this.dataManager, this.anomalyManager, this.bookManager, this.brain);
        if (getCommand("hollow") != null) {
            getCommand("hollow").setExecutor(cmd);
            getCommand("hollow").setTabCompleter(cmd);
        }

        new BukkitRunnable() {
            @Override
            public void run() {
                for (Player p : getServer().getOnlinePlayers()) {
                    PlayerData d = dataManager.get(p);
                    brain.tickObservation(p, d);
                    anomalyManager.updateHabitLocations(p, d);
                    anomalyManager.updateLevel(p, d);
                }
                anomalyManager.tick();
            }
        }.runTaskTimer(this, 40L, 40L);

        new BukkitRunnable() {
            @Override
            public void run() {
                dataManager.saveAll();
            }
        }.runTaskTimer(this, 6000L, 6000L);

        getLogger().info("TheHollow v8.0 Mega Edition ativo (IA Q-Learning + 14 vestigios).");
    }

    @Override
    public void onDisable() {
        if (this.anomalyManager != null) {
            this.anomalyManager.cleanupAll();
        }
        if (this.dataManager != null) {
            this.dataManager.saveAll();
        }
    }

    public PlayerDataManager getDataManager() { return dataManager; }
    public WorldAnomalyManager getAnomalyManager() { return anomalyManager; }
    public BookManager getBookManager() { return bookManager; }
    public HollowBrain getBrain() { return brain; }
}
