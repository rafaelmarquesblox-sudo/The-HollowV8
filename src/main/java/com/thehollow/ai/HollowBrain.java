package com.thehollow.ai;

import com.thehollow.TheHollowPlugin;
import com.thehollow.managers.PlayerData;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

public class HollowBrain {
    private final TheHollowPlugin plugin;
    private final Random rng = new Random();

    public HollowBrain(TheHollowPlugin plugin) {
        this.plugin = plugin;
    }

    public HollowAction selectAction(Player p, PlayerData d, boolean allowWorldTraces) {
        BehaviorState state = BehaviorState.detect(p, d.getBaseLocation());
        int lv = Math.max(1, d.getCurrentLevel());

        List<HollowAction> candidates = new ArrayList<>();
        for (HollowAction action : HollowAction.values()) {
            if (action.getMinLevel() > lv) continue;
            if (action.isWorldModification() && !allowWorldTraces) continue;
            if (!isContextuallyValid(state, action)) continue;
            candidates.add(action);
        }

        if (candidates.isEmpty()) {
            candidates.add(HollowAction.FOOTSTEPS);
        }

        if (candidates.size() > 1 && d.getLastAction() != null) {
            candidates.remove(d.getLastAction());
        }

        double epsilon = plugin.getConfig().getDouble("ai.exploration-rate", 0.20);
        if (rng.nextDouble() < epsilon) {
            return candidates.get(rng.nextInt(candidates.size()));
        }

        HollowAction best = candidates.get(0);
        double bestQ = effectiveScore(d, state, best);
        for (HollowAction cand : candidates) {
            double q = effectiveScore(d, state, cand);
            if (q > bestQ + 1e-6 || (Math.abs(q - bestQ) <= 1e-6 && rng.nextBoolean())) {
                bestQ = q;
                best = cand;
            }
        }
        return best;
    }

    private double effectiveScore(PlayerData d, BehaviorState state, HollowAction action) {
        double baseQ = d.getQValue(state, action);
        if (d.getCuriosityScore() > d.getCautionScore() + 1.0 && action.isWorldModification()) {
            baseQ += 0.08;
        } else if (d.getCautionScore() > d.getCuriosityScore() + 1.0 && !action.isWorldModification()) {
            baseQ += 0.08;
        }
        return baseQ;
    }

    private boolean isContextuallyValid(BehaviorState state, HollowAction action) {
        return switch (state) {
            case UNDERGROUND_MINING -> action == HollowAction.FOOTSTEPS
                || action == HollowAction.TORCHES
                || action == HollowAction.MIMIC_MINE
                || action == HollowAction.TUNNEL
                || action == HollowAction.SIGN_TRACE;
            case IN_BASE_IDLE -> action == HollowAction.FOOTSTEPS
                || action == HollowAction.TORCHES
                || action == HollowAction.DOOR
                || action == HollowAction.WINDOW_PEEK
                || action == HollowAction.FURNACE_ASH
                || action == HollowAction.WATCHER;
            case SURFACE_NIGHT, SURFACE_DAY -> action == HollowAction.FOOTSTEPS
                || action == HollowAction.ANIMALS
                || action == HollowAction.TREES
                || action == HollowAction.SIGN_TRACE
                || action == HollowAction.CROP_TRAMPLE
                || action == HollowAction.PYRAMID
                || action == HollowAction.CHEST_SWAP
                || action == HollowAction.FURNACE_ASH
                || action == HollowAction.WATCHER;
        };
    }

    public void beginObservationWindow(Player p, PlayerData d, BehaviorState state, HollowAction action, Location anomalyLoc) {
        long windowMs = plugin.getConfig().getLong("ai.observation-window-seconds", 15L) * 1000L;
        d.setPendingState(state);
        d.setPendingAction(action);
        d.setPendingAnomalyLoc(anomalyLoc != null ? anomalyLoc.clone() : p.getLocation().clone());
        d.setPendingDeadline(System.currentTimeMillis() + windowMs);
        d.setPendingAccumulatedReward(0.0);
        d.setPendingNoticed(false);
        d.setLastAction(action);
    }

    public void tickObservation(Player p, PlayerData d) {
        Location current = p.getLocation();
        Location prev = d.getLastObservedLoc();

        if (prev != null && prev.getWorld() != null && prev.getWorld().equals(current.getWorld())) {
            double yawDiff = Math.abs(wrapAngle(current.getYaw() - d.getLastObservedYaw()));

            if (yawDiff >= 135.0) {
                d.addCautionScore(0.05);
            }

            if (d.getPendingAction() != null) {
                if (yawDiff >= 105.0) {
                    d.addPendingReward(0.35);
                    d.addCautionScore(0.25);
                    d.setPendingNoticed(true);
                }

                Location target = d.getPendingAnomalyLoc();
                if (target != null && target.getWorld() != null && target.getWorld().equals(current.getWorld())) {
                    double prevDist = prev.distance(target);
                    double nowDist = current.distance(target);
                    if (prevDist - nowDist >= 2.2) {
                        d.addPendingReward(0.45);
                        d.addCuriosityScore(0.35);
                        d.setPendingNoticed(true);
                    }
                }

                Location base = d.getBaseLocation();
                if (base != null && base.getWorld() != null && base.getWorld().equals(current.getWorld())) {
                    if (p.isSprinting() && prev.distance(base) - current.distance(base) >= 3.0) {
                        d.addPendingReward(0.40);
                        d.addCautionScore(0.30);
                        d.setPendingNoticed(true);
                    }
                }

                if (System.currentTimeMillis() >= d.getPendingDeadline()) {
                    finalizeLearningStep(d);
                }
            }
        }

        d.setLastObservedLoc(current.clone());
        d.setLastObservedYaw(current.getYaw());
    }

    public void onPlayerChat(PlayerData d, String message) {
        if (d.getPendingAction() == null) return;
        String lower = message.toLowerCase();
        if (lower.contains("?") || lower.contains("quem") || lower.contains("ouviu")
            || lower.contains("que isso") || lower.contains("tocha") || lower.contains("tunel")
            || lower.contains("arvore") || lower.contains("porta") || lower.contains("bau")
            || lower.contains("placa") || lower.contains("janela") || lower.contains("fornalha")
            || lower.contains("alguem") || lower.contains("herobrine") || lower.contains("vi ")) {
            d.addPendingReward(0.65);
            d.addSuspicionScore(0.50);
        } else {
            d.addPendingReward(0.25);
            d.addSuspicionScore(0.15);
        }
        d.setPendingNoticed(true);
    }

    private void finalizeLearningStep(PlayerData d) {
        BehaviorState state = d.getPendingState();
        HollowAction action = d.getPendingAction();
        if (state == null || action == null) return;

        double reward = d.isPendingNoticed() ? Math.min(1.0, d.getPendingAccumulatedReward()) : -0.25;
        double alpha = plugin.getConfig().getDouble("ai.learning-rate", 0.25);
        double oldQ = d.getQValue(state, action);
        double newQ = oldQ + alpha * (reward - oldQ);

        d.setQValue(state, action, newQ);
        d.recordOutcome(d.isPendingNoticed());

        d.setPendingState(null);
        d.setPendingAction(null);
        d.setPendingAnomalyLoc(null);
        d.setPendingDeadline(0L);
    }

    public String classifyProfile(PlayerData d) {
        double cur = d.getCuriosityScore();
        double cau = d.getCautionScore();
        double sus = d.getSuspicionScore();
        if (cur < 0.4 && cau < 0.4 && sus < 0.4) {
            return "Em observacao";
        }
        if (sus >= cur && sus >= cau) {
            return "Desconfiado (checa tudo)";
        }
        if (cur >= cau) {
            return "Curioso (investiga vestigios)";
        }
        return "Cauteloso (vigia as costas)";
    }

    public List<String> formatTopLearnedStrategies(PlayerData d) {
        List<String> lines = new ArrayList<>();
        for (BehaviorState st : BehaviorState.values()) {
            HollowAction best = List.of(HollowAction.values()).stream()
                .max(Comparator.comparingDouble(a -> d.getQValue(st, a)))
                .orElse(HollowAction.FOOTSTEPS);
            double q = d.getQValue(st, best);
            lines.add(st.getLabel() + " -> " + best.getId() + " (Q=" + String.format("%.2f", q) + ")");
        }
        return lines;
    }

    private double wrapAngle(double angle) {
        angle %= 360.0;
        if (angle >= 180.0) angle -= 360.0;
        if (angle < -180.0) angle += 360.0;
        return angle;
    }
}
