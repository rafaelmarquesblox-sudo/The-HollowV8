package com.thehollow.ai;

import org.bukkit.Location;
import org.bukkit.entity.Player;

public enum BehaviorState {
    UNDERGROUND_MINING("Subterraneo (Minerando)"),
    IN_BASE_IDLE("Base (Organizando)"),
    SURFACE_NIGHT("Superficie (Noite)"),
    SURFACE_DAY("Superficie (Dia)");

    private final String label;

    BehaviorState(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static BehaviorState detect(Player p, Location baseLoc) {
        Location loc = p.getLocation();
        if (loc.getBlockY() < 52 && loc.getBlock().getLightFromSky() == 0) {
            return UNDERGROUND_MINING;
        }
        if (baseLoc != null && baseLoc.getWorld() != null && baseLoc.getWorld().equals(loc.getWorld())
            && baseLoc.distanceSquared(loc) <= 1024.0) {
            return IN_BASE_IDLE;
        }
        long time = loc.getWorld().getTime();
        if (time >= 13000L && time <= 23000L) {
            return SURFACE_NIGHT;
        }
        return SURFACE_DAY;
    }
}
