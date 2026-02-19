package com.nettest;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Q-Table for storing learned state-action values.
 * Uses a HashMap with string-encoded states as keys.
 */
public class QTable {
    // Maps "stateKey|actionIndex" -> Q-value
    private final Map<String, Double> table;
    private final Random random;

    public QTable() {
        table = new HashMap<>();
        random = new Random();
    }

    /**
     * Get the Q-value for a given state-action pair.
     */
    public double getQ(String stateKey, int action) {
        String key = stateKey + "|" + action;
        return table.getOrDefault(key, 0.0);
    }

    /**
     * Set the Q-value for a given state-action pair.
     */
    public void setQ(String stateKey, int action, double value) {
        String key = stateKey + "|" + action;
        table.put(key, value);
    }

    /**
     * Get the maximum Q-value across all actions for a given state.
     */
    public double getMaxQ(String stateKey, int actionCount) {
        double maxQ = Double.NEGATIVE_INFINITY;
        for (int a = 0; a < actionCount; a++) {
            double q = getQ(stateKey, a);
            if (q > maxQ) {
                maxQ = q;
            }
        }
        return maxQ == Double.NEGATIVE_INFINITY ? 0.0 : maxQ;
    }

    /**
     * Get the action with the highest Q-value for a given state.
     */
    public int getBestAction(String stateKey, int actionCount) {
        double maxQ = Double.NEGATIVE_INFINITY;
        int bestAction = 0;
        for (int a = 0; a < actionCount; a++) {
            double q = getQ(stateKey, a);
            if (q > maxQ) {
                maxQ = q;
                bestAction = a;
            }
        }
        return bestAction;
    }

    /**
     * Clear the entire Q-table.
     */
    public void clear() {
        table.clear();
    }

    public int size() {
        return table.size();
    }

    public Map<String, Double> getTable() {
        return table;
    }
}
