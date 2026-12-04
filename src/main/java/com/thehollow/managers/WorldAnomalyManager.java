package com.thehollow.managers;

import com.thehollow.TheHollowPlugin;
import com.thehollow.ai.BehaviorState;
import com.thehollow.ai.HollowAction;
import com.thehollow.ai.HollowBrain;
import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Chest;
import org.bukkit.block.Furnace;
import org.bukkit.block.Sign;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.type.Door;
import org.bukkit.block.sign.Side;
import org.bukkit.entity.Animals;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.LeatherArmorMeta;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class WorldAnomalyManager {
    private final TheHollowPlugin plugin;
    private final BookManager bookManager;
    private final HollowBrain brain;
    private final Random rng = new Random();
    private final long[] lvlMinutes = new long[11];
    private final Set<UUID> activeWatchers = ConcurrentHashMap.newKeySet();

    private static final List<String[]> SIGN_NOTES = List.of(
        new String[]{"", "nao desce mais", "", ""},
        new String[]{"essa tocha", "nao era minha", "", ""},
        new String[]{"", "ele ainda", "ta olhando?", ""},
        new String[]{"", "...", "", ""},
        new String[]{"voltei pra", "superficie", "", ""}
    );

    private double intensity;
    private long baseIntervalMs;
    private boolean allowWorldTraces;
    private boolean autoBooks;

    public WorldAnomalyManager(TheHollowPlugin plugin, BookManager bookManager, HollowBrain brain) {
        this.plugin = plugin;
        this.bookManager = bookManager;
        this.brain = brain;
        reloadSettings();
    }

    public void reloadSettings() {
        this.intensity = Math.max(0.1, plugin.getConfig().getDouble("settings.intensity", 1.0));
        long sec = Math.max(25L, plugin.getConfig().getLong("settings.base-interval-seconds", 95L));
        this.baseIntervalMs = sec * 1000L;
        this.allowWorldTraces = plugin.getConfig().getBoolean("settings.allow-world-traces", true);
        this.autoBooks = plugin.getConfig().getBoolean("settings.give-books-automatically", true);
        for (int i = 1; i <= 10; i++) {
            this.lvlMinutes[i] = plugin.getConfig().getLong("levels." + i, i * 30L);
        }
    }

    public boolean isWatcherEntity(UUID uuid) {
        return activeWatchers.contains(uuid);
    }

    public void cleanupAll() {
        for (UUID id : activeWatchers) {
            Entity e = Bukkit.getEntity(id);
            if (e != null && e.isValid()) {
                e.remove();
            }
        }
        activeWatchers.clear();
    }

    public void updateHabitLocations(Player p, PlayerData d) {
        Location current = p.getLocation();
        if (d.getBaseLocation() == null && d.getBlocksPlaced() >= 12) {
            d.setBaseLocation(current.clone());
        }
        if (rng.nextInt(15) == 0) {
            d.recordHabitWaypoint(current);
        }
    }

    public void updateLevel(Player p, PlayerData d) {
        long totalMin = d.getTotalMinutes();
        int calculated = 0;
        for (int i = 10; i >= 1; i--) {
            if (totalMin >= this.lvlMinutes[i]) {
                calculated = i;
                break;
            }
        }
        if (calculated > d.getCurrentLevel()) {
            d.setCurrentLevel(calculated);
            if (autoBooks) {
                int targetBook = switch (calculated) {
                    case 1 -> 1;
                    case 2, 3 -> 2;
                    case 4, 5 -> 3;
                    case 6, 7 -> 4;
                    case 8, 9 -> 5;
                    case 10 -> 6;
                    default -> 0;
                };
                if (targetBook > d.getHighestBookGiven()) {
                    bookManager.giveBook(p, targetBook);
                    d.setHighestBookGiven(targetBook);
                }
            }
        }
    }

    public void tick() {
        List<String> immune = plugin.getConfig().getStringList("settings.immune");
        long now = System.currentTimeMillis();

        for (Player p : Bukkit.getOnlinePlayers()) {
            if (immune.contains(p.getName())) continue;
            PlayerData d = plugin.getDataManager().get(p);
            if (d.getCurrentLevel() <= 0) continue;

            double levelSpeedup = 1.0 + (d.getCurrentLevel() * 0.05);
            long interval = Math.max(35000L, (long) (this.baseIntervalMs / (this.intensity * levelSpeedup)));

            if (now - d.getLastEventTime() >= interval) {
                d.setLastEventTime(now);
                BehaviorState state = BehaviorState.detect(p, d.getBaseLocation());
                HollowAction chosen = brain.selectAction(p, d, allowWorldTraces);
                Location anomalyLoc = executeAction(p, d, chosen);
                brain.beginObservationWindow(p, d, state, chosen, anomalyLoc);
            }
        }
    }

    public void forceSmartAction(Player p, PlayerData d, int levelOverride) {
        d.setCurrentLevel(Math.max(d.getCurrentLevel(), Math.max(1, Math.min(10, levelOverride))));
        BehaviorState state = BehaviorState.detect(p, d.getBaseLocation());
        HollowAction chosen = brain.selectAction(p, d, allowWorldTraces);
        Location anomalyLoc = executeAction(p, d, chosen);
        brain.beginObservationWindow(p, d, state, chosen, anomalyLoc);
    }

    public boolean forceNamedAction(Player p, PlayerData d, String actionId) {
        HollowAction action = HollowAction.fromId(actionId);
        if (action == null) return false;
        BehaviorState state = BehaviorState.detect(p, d.getBaseLocation());
        Location anomalyLoc = executeAction(p, d, action);
        brain.beginObservationWindow(p, d, state, action, anomalyLoc);
        return true;
    }

    public Location executeAction(Player p, PlayerData d, HollowAction action) {
        return switch (action) {
            case FOOTSTEPS -> subtleFootsteps(p);
            case TORCHES -> removeTorchesOutOfSight(p, 14);
            case DOOR -> silentDoorToggle(p, 14);
            case MIMIC_MINE -> distantPickaxeEcho(p);
            case TUNNEL -> carveTwoByTwoTunnel(p);
            case ANIMALS -> animalsStareAtForest(p);
            case TREES -> stripNearbyTreeLeaves(p);
            case SIGN_TRACE -> placeWeatheredSignTrace(p);
            case CROP_TRAMPLE -> subtleCropOrPathTrace(p);
            case PYRAMID -> buildSmallSandPyramid(p);
            case CHEST_SWAP -> swapTwoChestSlots(p, d);
            case FURNACE_ASH -> kindleBaseFurnace(p, d);
            case WINDOW_PEEK -> peekThroughBaseWindow(p);
            case WATCHER -> spawnDistantWatcher(p);
        };
    }

    private Location subtleFootsteps(Player p) {
        Block under = p.getLocation().add(0, -1, 0).getBlock();
        Sound stepSound = under.getType().isSolid() ? under.getBlockSoundGroup().getStepSound() : Sound.BLOCK_STONE_STEP;
        final float initialYaw = p.getLocation().getYaw();
        Location origin = behindLoc(p, 7);

        for (int i = 0; i < 3; i++) {
            final int step = i;
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!p.isOnline()) return;
                if (Math.abs(wrapAngle(p.getLocation().getYaw() - initialYaw)) > 75.0f) return;
                Location pos = behindLoc(p, 7 - step);
                p.playSound(pos, stepSound, 0.28f, 0.85f);
            }, i * 10L);
        }
        return origin;
    }

    private Location removeTorchesOutOfSight(Player p, int radius) {
        Location loc = p.getLocation();
        Vector viewDir = p.getEyeLocation().getDirection().normalize();
        List<Block> torches = new ArrayList<>();

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    Block b = loc.getWorld().getBlockAt(loc.getBlockX() + dx, loc.getBlockY() + dy, loc.getBlockZ() + dz);
                    Material m = b.getType();
                    if (m == Material.TORCH || m == Material.WALL_TORCH) {
                        Vector toBlock = b.getLocation().add(0.5, 0.5, 0.5).toVector().subtract(p.getEyeLocation().toVector()).normalize();
                        if (viewDir.dot(toBlock) < -0.15) {
                            torches.add(b);
                        }
                    }
                }
            }
        }

        if (torches.isEmpty()) return loc;
        Collections.shuffle(torches, rng);
        int count = Math.min(torches.size(), rng.nextBoolean() ? 1 : 2);
        Location firstLoc = torches.get(0).getLocation();
        for (int i = 0; i < count; i++) {
            torches.get(i).setType(Material.AIR, false);
        }
        return firstLoc;
    }

    private Location silentDoorToggle(Player p, int radius) {
        Location loc = p.getLocation();
        Vector viewDir = p.getEyeLocation().getDirection().normalize();

        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    Block b = loc.getWorld().getBlockAt(loc.getBlockX() + dx, loc.getBlockY() + dy, loc.getBlockZ() + dz);
                    if (b.getBlockData() instanceof Door door && door.getHalf() == Bisected.Half.BOTTOM) {
                        Vector toDoor = b.getLocation().toVector().subtract(p.getEyeLocation().toVector()).normalize();
                        if (viewDir.dot(toDoor) < 0.0) {
                            boolean next = !door.isOpen();
                            door.setOpen(next);
                            b.setBlockData(door);
                            p.playSound(b.getLocation(), next ? Sound.BLOCK_WOODEN_DOOR_OPEN : Sound.BLOCK_WOODEN_DOOR_CLOSE, 0.28f, 0.78f);
                            return b.getLocation();
                        }
                    }
                }
            }
        }
        return loc;
    }

    private Location distantPickaxeEcho(Player p) {
        Location soundOrigin = behindLoc(p, 11);
        for (int i = 0; i < 3; i++) {
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!p.isOnline()) return;
                p.playSound(soundOrigin, Sound.BLOCK_STONE_BREAK, 0.22f, 0.72f);
            }, i * 14L);
        }
        return soundOrigin;
    }

    private Location carveTwoByTwoTunnel(Player p) {
        Location base = p.getLocation();
        Vector back = base.getDirection().setY(0).normalize().multiply(-1);
        BlockFace dir = vectorToCardinal(back);
        BlockFace side = getRightFace(dir);

        Block start = base.getBlock().getRelative(dir, 10);
        if (!isNaturalStone(start.getType()) || !isNaturalStone(start.getRelative(BlockFace.UP).getType())) {
            return base;
        }

        for (int step = 0; step < 6; step++) {
            Block b00 = start.getRelative(dir, step);
            Block b01 = b00.getRelative(BlockFace.UP);
            Block b10 = b00.getRelative(side);
            Block b11 = b10.getRelative(BlockFace.UP);

            if (isNaturalStone(b00.getType())) b00.setType(Material.AIR, false);
            if (isNaturalStone(b01.getType())) b01.setType(Material.AIR, false);
            if (isNaturalStone(b10.getType())) b10.setType(Material.AIR, false);
            if (isNaturalStone(b11.getType())) b11.setType(Material.AIR, false);
        }

        Block corner = start.getRelative(dir, 5);
        for (int leg = 1; leg <= 3; leg++) {
            Block c0 = corner.getRelative(side, leg);
            Block c1 = c0.getRelative(BlockFace.UP);
            if (isNaturalStone(c0.getType())) c0.setType(Material.AIR, false);
            if (isNaturalStone(c1.getType())) c1.setType(Material.AIR, false);
        }

        if (corner.getRelative(BlockFace.DOWN).getType().isSolid()) {
            corner.setType(Material.REDSTONE_TORCH, false);
        }
        return start.getLocation();
    }

    private Location animalsStareAtForest(Player p) {
        Location focalPoint = p.getLocation().clone().add((rng.nextDouble() - 0.5) * 40, 2, (rng.nextDouble() - 0.5) * 40);
        int count = 0;
        for (Entity e : p.getNearbyEntities(24, 8, 24)) {
            if (e instanceof Animals && e instanceof LivingEntity le) {
                Vector dir = focalPoint.toVector().subtract(e.getLocation().toVector()).normalize();
                Location facing = e.getLocation().clone();
                facing.setDirection(dir);
                le.teleport(facing);
                if (e instanceof Mob mob) {
                    mob.setAware(false);
                    Bukkit.getScheduler().runTaskLater(plugin, () -> {
                        if (mob.isValid()) mob.setAware(true);
                    }, 80L);
                }
                count++;
                if (count >= 4) break;
            }
        }
        return focalPoint;
    }

    private Location stripNearbyTreeLeaves(Player p) {
        Location loc = p.getLocation();
        Vector viewDir = p.getEyeLocation().getDirection().normalize();
        List<Block> candidateLogs = new ArrayList<>();

        for (int attempts = 0; attempts < 30; attempts++) {
            double angle = rng.nextDouble() * Math.PI * 2;
            double dist = 28 + rng.nextDouble() * 32;
            int x = loc.getBlockX() + (int) Math.round(Math.cos(angle) * dist);
            int z = loc.getBlockZ() + (int) Math.round(Math.sin(angle) * dist);
            int y = loc.getWorld().getHighestBlockYAt(x, z);
            Block top = loc.getWorld().getBlockAt(x, y, z);

            Vector toTree = top.getLocation().toVector().subtract(p.getEyeLocation().toVector()).normalize();
            if (viewDir.dot(toTree) > 0.25) continue;

            if (Tag.LEAVES.isTagged(top.getType())) {
                candidateLogs.add(top);
            }
        }

        if (candidateLogs.isEmpty()) return loc;
        Block target = candidateLogs.get(0);
        for (int dx = -4; dx <= 4; dx++) {
            for (int dy = -6; dy <= 4; dy++) {
                for (int dz = -4; dz <= 4; dz++) {
                    Block b = target.getRelative(dx, dy, dz);
                    if (Tag.LEAVES.isTagged(b.getType())) {
                        b.setType(Material.AIR, false);
                    }
                }
            }
        }
        return target.getLocation();
    }

    private Location placeWeatheredSignTrace(Player p) {
        Location spot = behindLoc(p, 10);
        int y = p.getLocation().getBlockY();
        Block ground = p.getWorld().getBlockAt(spot.getBlockX(), y - 1, spot.getBlockZ());
        Block air = ground.getRelative(BlockFace.UP);

        if (!ground.getType().isSolid() || air.getType() != Material.AIR) {
            return p.getLocation();
        }

        air.setType(Material.OAK_SIGN, false);
        if (air.getState() instanceof Sign sign) {
            String[] lines = SIGN_NOTES.get(rng.nextInt(SIGN_NOTES.size()));
            for (int i = 0; i < 4; i++) {
                sign.getSide(Side.FRONT).setLine(i, lines[i]);
            }
            sign.update(true, false);
        }
        return air.getLocation();
    }

    private Location subtleCropOrPathTrace(Player p) {
        Location loc = p.getLocation();
        Vector viewDir = p.getEyeLocation().getDirection().normalize();

        for (int dx = -18; dx <= 18; dx++) {
            for (int dy = -2; dy <= 2; dy++) {
                for (int dz = -18; dz <= 18; dz++) {
                    Block b = loc.getWorld().getBlockAt(loc.getBlockX() + dx, loc.getBlockY() + dy, loc.getBlockZ() + dz);
                    if (b.getType() == Material.FARMLAND) {
                        Vector toFarm = b.getLocation().toVector().subtract(p.getEyeLocation().toVector()).normalize();
                        if (viewDir.dot(toFarm) < 0.0) {
                            b.setType(Material.DIRT, false);
                            return b.getLocation();
                        }
                    }
                }
            }
        }

        Location trailStart = behindLoc(p, 14);
        int hy = p.getWorld().getHighestBlockYAt(trailStart);
        Block b = p.getWorld().getBlockAt(trailStart.getBlockX(), hy, trailStart.getBlockZ());
        if (b.getType() == Material.GRASS_BLOCK) {
            b.setType(Material.DIRT_PATH, false);
            return b.getLocation();
        }
        return loc;
    }

    private Location buildSmallSandPyramid(Player p) {
        Location loc = p.getLocation();
        Vector viewDir = p.getEyeLocation().getDirection().normalize();

        for (int attempt = 0; attempt < 25; attempt++) {
            double angle = rng.nextDouble() * Math.PI * 2;
            double dist = 30 + rng.nextDouble() * 30;
            int cx = loc.getBlockX() + (int) Math.round(Math.cos(angle) * dist);
            int cz = loc.getBlockZ() + (int) Math.round(Math.sin(angle) * dist);
            int cy = loc.getWorld().getHighestBlockYAt(cx, cz);

            Block ground = loc.getWorld().getBlockAt(cx, cy, cz);
            Vector toSpot = ground.getLocation().toVector().subtract(p.getEyeLocation().toVector()).normalize();
            if (viewDir.dot(toSpot) > 0.20) continue;

            if (ground.getType() == Material.SAND) {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        Block b = loc.getWorld().getBlockAt(cx + dx, cy + 1, cz + dz);
                        if (b.getType() == Material.AIR) {
                            b.setType(Material.SAND, false);
                        }
                    }
                }
                Block apex = loc.getWorld().getBlockAt(cx, cy + 2, cz);
                if (apex.getType() == Material.AIR) {
                    apex.setType(Material.SAND, false);
                }
                return apex.getLocation();
            }
        }
        return loc;
    }

    private Location swapTwoChestSlots(Player p, PlayerData d) {
        Location chestLoc = d.getChestLocation();
        if (chestLoc == null || chestLoc.getWorld() == null || !chestLoc.getWorld().equals(p.getWorld())) {
            return p.getLocation();
        }
        if (chestLoc.distanceSquared(p.getLocation()) < 1225.0) {
            return p.getLocation();
        }
        if (chestLoc.getBlock().getState() instanceof Chest chest) {
            Inventory inv = chest.getBlockInventory();
            List<Integer> occupied = new ArrayList<>();
            List<Integer> empty = new ArrayList<>();
            for (int i = 0; i < inv.getSize(); i++) {
                ItemStack item = inv.getItem(i);
                if (item != null && item.getType() != Material.AIR) {
                    occupied.add(i);
                } else {
                    empty.add(i);
                }
            }
            if (!occupied.isEmpty() && !empty.isEmpty()) {
                int from = occupied.get(rng.nextInt(occupied.size()));
                int to = empty.get(rng.nextInt(empty.size()));
                ItemStack moved = inv.getItem(from);
                inv.setItem(from, null);
                inv.setItem(to, moved);
                return chestLoc;
            }
        }
        return p.getLocation();
    }

    private Location kindleBaseFurnace(Player p, PlayerData d) {
        Location furnaceLoc = d.getFurnaceLocation();
        if (furnaceLoc == null || furnaceLoc.getWorld() == null || !furnaceLoc.getWorld().equals(p.getWorld())) {
            return p.getLocation();
        }
        if (furnaceLoc.getBlock().getState() instanceof Furnace furnace) {
            if (furnace.getInventory().getFuel() == null) {
                furnace.getInventory().setFuel(new ItemStack(Material.STICK, 1));
                furnace.setBurnTime((short) 100);
                furnace.update(true, false);
                return furnaceLoc;
            }
        }
        return p.getLocation();
    }

    private Location peekThroughBaseWindow(Player p) {
        Location loc = p.getLocation();
        Vector viewDir = p.getEyeLocation().getDirection().normalize();

        for (int dx = -12; dx <= 12; dx++) {
            for (int dy = -1; dy <= 2; dy++) {
                for (int dz = -12; dz <= 12; dz++) {
                    Block glass = loc.getWorld().getBlockAt(loc.getBlockX() + dx, loc.getBlockY() + dy, loc.getBlockZ() + dz);
                    Material m = glass.getType();
                    if (m == Material.GLASS || m == Material.GLASS_PANE || m.name().endsWith("STAINED_GLASS") || m.name().endsWith("STAINED_GLASS_PANE")) {
                        Vector toGlass = glass.getLocation().toVector().subtract(p.getEyeLocation().toVector()).normalize();
                        if (viewDir.dot(toGlass) > 0.35) continue;

                        Vector outsideDir = toGlass.setY(0).normalize();
                        Location outside = glass.getLocation().add(0.5, -1.0, 0.5).add(outsideDir.multiply(2.0));
                        if (outside.getBlock().getType() == Material.AIR && outside.clone().add(0, 1, 0).getBlock().getType() == Material.AIR) {
                            Vector lookIn = loc.toVector().subtract(outside.toVector()).setY(0).normalize();
                            outside.setDirection(lookIn);
                            spawnTimedWatcherAt(p, outside, 120);
                            return outside;
                        }
                    }
                }
            }
        }
        return spawnDistantWatcher(p);
    }

    private Location spawnDistantWatcher(Player p) {
        Vector forward = p.getLocation().getDirection().setY(0).normalize();
        double offsetDeg = (rng.nextBoolean() ? 1 : -1) * (38.0 + rng.nextDouble() * 35.0);
        double rad = Math.toRadians(offsetDeg);
        Vector dir = new Vector(
            forward.getX() * Math.cos(rad) - forward.getZ() * Math.sin(rad),
            0,
            forward.getX() * Math.sin(rad) + forward.getZ() * Math.cos(rad)
        );

        double dist = 42.0 + rng.nextDouble() * 14.0;
        Location spawnLoc = p.getLocation().clone().add(dir.multiply(dist));
        int y = p.getWorld().getHighestBlockYAt(spawnLoc);
        spawnLoc.setY(y + 1.0);

        if (!spawnLoc.clone().add(0, -1, 0).getBlock().getType().isSolid()) {
            return p.getLocation();
        }

        Vector lookAtPlayer = p.getLocation().toVector().subtract(spawnLoc.toVector()).setY(0).normalize();
        spawnLoc.setDirection(lookAtPlayer);
        spawnTimedWatcherAt(p, spawnLoc, 180);
        return spawnLoc;
    }

    private void spawnTimedWatcherAt(Player p, Location spawnLoc, int maxTicks) {
        ArmorStand watcher = createWatcherEntity(spawnLoc);
        UUID id = watcher.getUniqueId();
        activeWatchers.add(id);

        new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                ticks += 2;
                if (!watcher.isValid() || !p.isOnline() || ticks >= maxTicks) {
                    removeSilently(watcher, id);
                    cancel();
                    return;
                }

                Vector look = p.getLocation().toVector().subtract(watcher.getLocation().toVector()).setY(0);
                if (look.lengthSquared() > 0.01) {
                    Location turned = watcher.getLocation();
                    turned.setDirection(look.normalize());
                    watcher.teleport(turned);
                }

                Vector toWatcher = watcher.getEyeLocation().toVector().subtract(p.getEyeLocation().toVector()).normalize();
                double dot = p.getEyeLocation().getDirection().normalize().dot(toWatcher);
                double distSq = watcher.getLocation().distanceSquared(p.getLocation());

                if (dot > 0.89 || distSq < 484.0) {
                    removeSilently(watcher, id);
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 2L, 2L);
    }

    private ArmorStand createWatcherEntity(Location loc) {
        ArmorStand stand = (ArmorStand) loc.getWorld().spawnEntity(loc, EntityType.ARMOR_STAND);
        stand.setInvisible(true);
        stand.setInvulnerable(true);
        stand.setGravity(false);
        stand.setSilent(true);
        stand.setBasePlate(false);
        stand.setArms(false);
        stand.setCanPickupItems(false);

        EntityEquipment eq = stand.getEquipment();
        if (eq != null) {
            ItemStack head = new ItemStack(Material.CARVED_PUMPKIN);
            ItemMeta hm = head.getItemMeta();
            if (hm != null) {
                hm.setCustomModelData(7010);
                head.setItemMeta(hm);
            }
            eq.setHelmet(head);
            eq.setChestplate(dyedLeather(Material.LEATHER_CHESTPLATE, Color.fromRGB(16, 88, 102)));
            eq.setLeggings(dyedLeather(Material.LEATHER_LEGGINGS, Color.fromRGB(36, 44, 88)));
            eq.setBoots(dyedLeather(Material.LEATHER_BOOTS, Color.fromRGB(48, 48, 52)));
        }
        return stand;
    }

    private ItemStack dyedLeather(Material mat, Color color) {
        ItemStack item = new ItemStack(mat);
        if (item.getItemMeta() instanceof LeatherArmorMeta meta) {
            meta.setColor(color);
            item.setItemMeta(meta);
        }
        return item;
    }

    private void removeSilently(ArmorStand stand, UUID id) {
        activeWatchers.remove(id);
        if (stand != null && stand.isValid()) {
            stand.remove();
        }
    }

    private Location behindLoc(Player p, int distance) {
        Vector back = p.getLocation().getDirection().setY(0).normalize().multiply(-distance);
        return p.getLocation().clone().add(back);
    }

    private boolean isNaturalStone(Material m) {
        return m == Material.STONE || m == Material.DEEPSLATE || m == Material.TUFF
            || m == Material.ANDESITE || m == Material.DIORITE || m == Material.GRANITE;
    }

    private BlockFace vectorToCardinal(Vector v) {
        if (Math.abs(v.getX()) > Math.abs(v.getZ())) {
            return v.getX() > 0 ? BlockFace.EAST : BlockFace.WEST;
        }
        return v.getZ() > 0 ? BlockFace.SOUTH : BlockFace.NORTH;
    }

    private BlockFace getRightFace(BlockFace face) {
        return switch (face) {
            case NORTH -> BlockFace.EAST;
            case EAST -> BlockFace.SOUTH;
            case SOUTH -> BlockFace.WEST;
            case WEST -> BlockFace.NORTH;
            default -> BlockFace.EAST;
        };
    }

    private float wrapAngle(float angle) {
        angle %= 360.0f;
        if (angle >= 180.0f) angle -= 360.0f;
        if (angle < -180.0f) angle += 360.0f;
        return angle;
    }
}
