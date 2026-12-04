package com.thehollow.managers;

import com.thehollow.ai.BehaviorState;
import com.thehollow.ai.HollowAction;
import org.bukkit.Location;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class PlayerData {
    private long totalMinutesOnline;
    private int currentLevel;
    private long sessionStartTime;
    private long lastEventTime;
    private int totalEvents;
    private int noticedEvents;
    private Location baseLocation;
    private Location chestLocation;
    private Location furnaceLocation;
    private int highestBookGiven;

    private final List<Location> habitWaypoints = new ArrayList<>();
    private final Map<BehaviorState, Map<HollowAction, Double>> qTable = new EnumMap<>(BehaviorState.class);

    private double curiosityScore;
    private double cautionScore;
    private double suspicionScore;

    private BehaviorState pendingState;
    private HollowAction pendingAction;
    private Location pendingAnomalyLoc;
    private long pendingDeadline;
    private double pendingAccumulatedReward;
    private boolean pendingNoticed;

    private HollowAction lastAction;
    private Location lastObservedLoc;
    private double lastObservedYaw;

    private int blocksMined;
    private int blocksPlaced;
    private double averageMiningY;

    public PlayerData() {
        this.totalMinutesOnline = 0L;
        this.currentLevel = 0;
        this.sessionStartTime = System.currentTimeMillis();
        this.lastEventTime = 0L;
        this.totalEvents = 0;
        this.noticedEvents = 0;
        this.highestBookGiven = 0;
        this.averageMiningY = 40.0;

        for (BehaviorState st : BehaviorState.values()) {
            Map<HollowAction, Double> row = new EnumMap<>(HollowAction.class);
            for (HollowAction act : HollowAction.values()) {
                row.put(act, 0.20);
            }
            qTable.put(st, row);
        }
    }

    public double getQValue(BehaviorState state, HollowAction action) {
        return qTable.get(state).getOrDefault(action, 0.20);
    }

    public void setQValue(BehaviorState state, HollowAction action, double value) {
        double clamped = Math.max(-1.0, Math.min(1.5, value));
        qTable.get(state).put(action, clamped);
    }

    public void recordHabitWaypoint(Location loc) {
        if (loc == null || loc.getWorld() == null) return;
        for (Location existing : habitWaypoints) {
            if (existing.getWorld() != null && existing.getWorld().equals(loc.getWorld())
                && existing.distanceSquared(loc) < 400.0) {
                return;
            }
        }
        if (habitWaypoints.size() >= 8) {
            habitWaypoints.remove(0);
        }
        habitWaypoints.add(loc.clone());
    }

    public List<Location> getHabitWaypoints() { return habitWaypoints; }

    public void recordOutcome(boolean noticed) {
        this.totalEvents++;
        if (noticed) {
            this.noticedEvents++;
        }
    }

    public void saveSession() {
        long now = System.currentTimeMillis();
        long elapsedMinutes = Math.max(0L, (now - this.sessionStartTime) / 60000L);
        if (elapsedMinutes > 0L) {
            this.totalMinutesOnline += elapsedMinutes;
            this.sessionStartTime += elapsedMinutes * 60000L;
        }
    }

    public long getTotalMinutes() {
        long now = System.currentTimeMillis();
        long currentSessionMin = Math.max(0L, (now - this.sessionStartTime) / 60000L);
        return this.totalMinutesOnline + currentSessionMin;
    }

    public long getTotalMinutesOnline() { return totalMinutesOnline; }
    public void setTotalMinutesOnline(long totalMinutesOnline) { this.totalMinutesOnline = totalMinutesOnline; }

    public int getCurrentLevel() { return currentLevel; }
    public void setCurrentLevel(int currentLevel) { this.currentLevel = currentLevel; }

    public long getSessionStartTime() { return sessionStartTime; }
    public void setSessionStartTime(long sessionStartTime) { this.sessionStartTime = sessionStartTime; }

    public long getLastEventTime() { return lastEventTime; }
    public void setLastEventTime(long lastEventTime) { this.lastEventTime = lastEventTime; }

    public int getTotalEvents() { return totalEvents; }
    public void setTotalEvents(int totalEvents) { this.totalEvents = totalEvents; }

    public int getNoticedEvents() { return noticedEvents; }
    public void setNoticedEvents(int noticedEvents) { this.noticedEvents = noticedEvents; }

    public Location getBaseLocation() { return baseLocation; }
    public void setBaseLocation(Location baseLocation) { this.baseLocation = baseLocation; }

    public Location getChestLocation() { return chestLocation; }
    public void setChestLocation(Location chestLocation) { this.chestLocation = chestLocation; }

    public Location getFurnaceLocation() { return furnaceLocation; }
    public void setFurnaceLocation(Location furnaceLocation) { this.furnaceLocation = furnaceLocation; }

    public int getHighestBookGiven() { return highestBookGiven; }
    public void setHighestBookGiven(int highestBookGiven) { this.highestBookGiven = highestBookGiven; }

    public double getCuriosityScore() { return curiosityScore; }
    public void setCuriosityScore(double curiosityScore) { this.curiosityScore = curiosityScore; }
    public void addCuriosityScore(double delta) { this.curiosityScore = Math.min(25.0, this.curiosityScore + delta); }

    public double getCautionScore() { return cautionScore; }
    public void setCautionScore(double cautionScore) { this.cautionScore = cautionScore; }
    public void addCautionScore(double delta) { this.cautionScore = Math.min(25.0, this.cautionScore + delta); }

    public double getSuspicionScore() { return suspicionScore; }
    public void setSuspicionScore(double suspicionScore) { this.suspicionScore = suspicionScore; }
    public void addSuspicionScore(double delta) { this.suspicionScore = Math.min(25.0, this.suspicionScore + delta); }

    public BehaviorState getPendingState() { return pendingState; }
    public void setPendingState(BehaviorState pendingState) { this.pendingState = pendingState; }

    public HollowAction getPendingAction() { return pendingAction; }
    public void setPendingAction(HollowAction pendingAction) { this.pendingAction = pendingAction; }

    public Location getPendingAnomalyLoc() { return pendingAnomalyLoc; }
    public void setPendingAnomalyLoc(Location pendingAnomalyLoc) { this.pendingAnomalyLoc = pendingAnomalyLoc; }

    public long getPendingDeadline() { return pendingDeadline; }
    public void setPendingDeadline(long pendingDeadline) { this.pendingDeadline = pendingDeadline; }

    public double getPendingAccumulatedReward() { return pendingAccumulatedReward; }
    public void setPendingAccumulatedReward(double pendingAccumulatedReward) { this.pendingAccumulatedReward = pendingAccumulatedReward; }
    public void addPendingReward(double delta) { this.pendingAccumulatedReward += delta; }

    public boolean isPendingNoticed() { return pendingNoticed; }
    public void setPendingNoticed(boolean pendingNoticed) { this.pendingNoticed = pendingNoticed; }

    public HollowAction getLastAction() { return lastAction; }
    public void setLastAction(HollowAction lastAction) { this.lastAction = lastAction; }

    public Location getLastObservedLoc() { return lastObservedLoc; }
    public void setLastObservedLoc(Location lastObservedLoc) { this.lastObservedLoc = lastObservedLoc; }

    public double getLastObservedYaw() { return lastObservedYaw; }
    public void setLastObservedYaw(double lastObservedYaw) { this.lastObservedYaw = lastObservedYaw; }

    public int getBlocksMined() { return blocksMined; }
    public void recordBlockMined(int y) {
        this.blocksMined++;
        if (y < 55) {
            this.averageMiningY = (this.averageMiningY * 0.92) + (y * 0.08);
        }
    }

    public int getBlocksPlaced() { return blocksPlaced; }
    public void incrementBlocksPlaced() { this.blocksPlaced++; }

    public double getAverageMiningY() { return averageMiningY; }
    public void setAverageMiningY(double averageMiningY) { this.averageMiningY = averageMiningY; }
}
