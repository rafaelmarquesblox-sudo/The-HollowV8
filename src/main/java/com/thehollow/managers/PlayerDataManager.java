package com.thehollow.managers;

import com.thehollow.TheHollowPlugin;
import com.thehollow.ai.BehaviorState;
import com.thehollow.ai.HollowAction;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class PlayerDataManager {
    private final TheHollowPlugin plugin;
    private final Map<UUID, PlayerData> cache = new HashMap<>();
    private final File dataFolder;

    public PlayerDataManager(TheHollowPlugin plugin) {
        this.plugin = plugin;
        this.dataFolder = new File(plugin.getDataFolder(), "data");
        if (!this.dataFolder.exists()) {
            this.dataFolder.mkdirs();
        }
    }

    public PlayerData get(Player p) {
        return this.cache.computeIfAbsent(p.getUniqueId(), uuid -> load(p));
    }

    public PlayerData load(Player p) {
        File file = new File(this.dataFolder, p.getUniqueId() + ".yml");
        PlayerData d = new PlayerData();
        d.setSessionStartTime(System.currentTimeMillis());

        if (!file.exists()) {
            return d;
        }

        YamlConfiguration c = YamlConfiguration.loadConfiguration(file);
        d.setTotalMinutesOnline(c.getLong("minutes", 0L));
        d.setCurrentLevel(c.getInt("level", 0));
        d.setHighestBookGiven(c.getInt("highestBook", 0));
        d.setLastEventTime(c.getLong("lastEvent", 0L));
        d.setTotalEvents(c.getInt("stats.totalEvents", 0));
        d.setNoticedEvents(c.getInt("stats.noticedEvents", 0));
        d.setAverageMiningY(c.getDouble("stats.avgMiningY", 40.0));
        d.setCuriosityScore(c.getDouble("profile.curiosity", 0.0));
        d.setCautionScore(c.getDouble("profile.caution", 0.0));
        d.setSuspicionScore(c.getDouble("profile.suspicion", 0.0));

        d.setBaseLocation(readLoc(c, "base"));
        d.setChestLocation(readLoc(c, "chest"));
        d.setFurnaceLocation(readLoc(c, "furnace"));

        for (String raw : c.getStringList("waypoints")) {
            String[] parts = raw.split(",");
            if (parts.length == 4) {
                World w = Bukkit.getWorld(parts[0]);
                if (w != null) {
                    try {
                        d.recordHabitWaypoint(new Location(w,
                            Double.parseDouble(parts[1]),
                            Double.parseDouble(parts[2]),
                            Double.parseDouble(parts[3])));
                    } catch (NumberFormatException ignored) { }
                }
            }
        }

        for (BehaviorState st : BehaviorState.values()) {
            for (HollowAction act : HollowAction.values()) {
                String path = "qtable." + st.name() + "." + act.getId();
                if (c.contains(path)) {
                    d.setQValue(st, act, c.getDouble(path));
                }
            }
        }
        return d;
    }

    public void save(Player p) {
        PlayerData d = this.cache.get(p.getUniqueId());
        if (d == null) return;
        d.saveSession();

        File file = new File(this.dataFolder, p.getUniqueId() + ".yml");
        YamlConfiguration c = new YamlConfiguration();
        c.set("name", p.getName());
        c.set("minutes", d.getTotalMinutesOnline());
        c.set("level", d.getCurrentLevel());
        c.set("highestBook", d.getHighestBookGiven());
        c.set("lastEvent", d.getLastEventTime());
        c.set("stats.totalEvents", d.getTotalEvents());
        c.set("stats.noticedEvents", d.getNoticedEvents());
        c.set("stats.avgMiningY", d.getAverageMiningY());
        c.set("profile.curiosity", d.getCuriosityScore());
        c.set("profile.caution", d.getCautionScore());
        c.set("profile.suspicion", d.getSuspicionScore());

        saveLoc(c, "base", d.getBaseLocation());
        saveLoc(c, "chest", d.getChestLocation());
        saveLoc(c, "furnace", d.getFurnaceLocation());

        List<String> wpStrings = new ArrayList<>();
        for (Location wp : d.getHabitWaypoints()) {
            if (wp.getWorld() != null) {
                wpStrings.add(wp.getWorld().getName() + "," + wp.getBlockX() + "," + wp.getBlockY() + "," + wp.getBlockZ());
            }
        }
        c.set("waypoints", wpStrings);

        for (BehaviorState st : BehaviorState.values()) {
            for (HollowAction act : HollowAction.values()) {
                c.set("qtable." + st.name() + "." + act.getId(), d.getQValue(st, act));
            }
        }

        try {
            c.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Falha ao salvar dados de " + p.getName() + ": " + e.getMessage());
        }
    }

    private Location readLoc(YamlConfiguration c, String prefix) {
        if (!c.contains(prefix + ".world")) return null;
        World w = Bukkit.getWorld(c.getString(prefix + ".world", "world"));
        if (w == null) return null;
        return new Location(w, c.getDouble(prefix + ".x"), c.getDouble(prefix + ".y"), c.getDouble(prefix + ".z"));
    }

    private void saveLoc(YamlConfiguration c, String prefix, Location loc) {
        if (loc != null && loc.getWorld() != null) {
            c.set(prefix + ".world", loc.getWorld().getName());
            c.set(prefix + ".x", loc.getX());
            c.set(prefix + ".y", loc.getY());
            c.set(prefix + ".z", loc.getZ());
        }
    }

    public void saveAll() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            save(p);
        }
    }

    public void reset(Player p) {
        PlayerData fresh = new PlayerData();
        fresh.setSessionStartTime(System.currentTimeMillis());
        this.cache.put(p.getUniqueId(), fresh);
        File file = new File(this.dataFolder, p.getUniqueId() + ".yml");
        if (file.exists()) {
            file.delete();
        }
    }

    public void unload(Player p) {
        save(p);
        this.cache.remove(p.getUniqueId());
    }
}
