package com.thehollow.events;

import com.thehollow.TheHollowPlugin;
import com.thehollow.ai.HollowBrain;
import com.thehollow.managers.PlayerData;
import com.thehollow.managers.PlayerDataManager;
import com.thehollow.managers.WorldAnomalyManager;
import io.papermc.paper.event.player.AsyncChatEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class PlayerListener implements Listener {
    private final TheHollowPlugin plugin;
    private final PlayerDataManager dataManager;
    private final WorldAnomalyManager anomalyManager;
    private final HollowBrain brain;

    public PlayerListener(TheHollowPlugin plugin, PlayerDataManager dataManager, WorldAnomalyManager anomalyManager, HollowBrain brain) {
        this.plugin = plugin;
        this.dataManager = dataManager;
        this.anomalyManager = anomalyManager;
        this.brain = brain;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent e) {
        dataManager.get(e.getPlayer());

        if (plugin.getConfig().getBoolean("resource-pack.enabled", false)) {
            String url = plugin.getConfig().getString("resource-pack.url", "");
            String sha1 = plugin.getConfig().getString("resource-pack.sha1", "");
            if (url != null && !url.isBlank()) {
                e.getPlayer().setResourcePack(url, sha1);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        dataManager.unload(e.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent e) {
        PlayerData d = dataManager.get(e.getPlayer());
        d.recordBlockMined(e.getBlock().getY());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent e) {
        PlayerData d = dataManager.get(e.getPlayer());
        d.incrementBlocksPlaced();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getClickedBlock() != null) {
            PlayerData d = dataManager.get(e.getPlayer());
            Location loc = e.getClickedBlock().getLocation();
            switch (e.getClickedBlock().getType()) {
                case CHEST, BARREL, TRAPPED_CHEST -> d.setChestLocation(loc);
                case FURNACE, BLAST_FURNACE, SMOKER -> d.setFurnaceLocation(loc);
                case CRAFTING_TABLE, WHITE_BED, RED_BED, BLUE_BED -> {
                    if (d.getBaseLocation() == null) {
                        d.setBaseLocation(loc);
                    }
                }
                default -> { }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onChat(AsyncChatEvent e) {
        String plain = PlainTextComponentSerializer.plainText().serialize(e.message());
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (e.getPlayer().isOnline()) {
                PlayerData d = dataManager.get(e.getPlayer());
                brain.onPlayerChat(d, plain);
            }
        });
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onEntityInteract(PlayerInteractAtEntityEvent e) {
        if (anomalyManager.isWatcherEntity(e.getRightClicked().getUniqueId())) {
            e.setCancelled(true);
        }
    }
}
