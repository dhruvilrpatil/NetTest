package com.nettest;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Manages the Q-Learning training loop across episodes.
 * Runs training on a background thread to avoid blocking the UI.
 */
public class TrainingManager {

    private final NetworkEnvironment environment;
    private final RLAgent agent;
    private final int totalEpisodes;
    private final int maxStepsPerEpisode;

    private final AtomicBoolean running = new AtomicBoolean(false);
    private final AtomicBoolean paused = new AtomicBoolean(false);
    private Thread trainingThread;

    // Episode results
    private final List<EpisodeResult> results = new ArrayList<>();
    private List<String> bestPath = new ArrayList<>();
    private double bestReward = Double.NEGATIVE_INFINITY;

    // Callback for UI updates (called per step)
    private Consumer<StepUpdate> onStepUpdate;
    // Callback when episode completes
    private Consumer<EpisodeResult> onEpisodeComplete;
    // Callback when all training completes
    private Runnable onTrainingComplete;

    public TrainingManager(NetworkEnvironment environment, RLAgent agent,
                           int totalEpisodes, int maxStepsPerEpisode) {
        this.environment = environment;
        this.agent = agent;
        this.totalEpisodes = totalEpisodes;
        this.maxStepsPerEpisode = maxStepsPerEpisode;
    }

    /**
     * Start training on a background thread.
     */
    public void startTraining() {
        if (running.get()) return;
        running.set(true);
        paused.set(false);

        trainingThread = new Thread(() -> {
            for (int episode = 1; episode <= totalEpisodes && running.get(); episode++) {
                // Wait while paused
                while (paused.get() && running.get()) {
                    try { Thread.sleep(50); } catch (InterruptedException e) { break; }
                }
                if (!running.get()) break;

                environment.reset();
                agent.reset(environment.getPc1());

                double totalReward = 0;
                int steps = 0;
                boolean success = false;

                for (int step = 0; step < maxStepsPerEpisode && running.get(); step++) {
                    while (paused.get() && running.get()) {
                        try { Thread.sleep(50); } catch (InterruptedException e) { break; }
                    }
                    if (!running.get()) break;

                    int action = agent.chooseAction();
                    RLAgent.StepResult result = agent.step(action, environment);

                    totalReward += result.reward;
                    steps++;

                    // Notify UI of step
                    if (onStepUpdate != null) {
                        StepUpdate update = new StepUpdate(
                            episode, steps, result.actionDescription, result.reward,
                            totalReward, agent.getEpsilon(), agent.getCurrentNode(),
                            result.done
                        );
                        onStepUpdate.accept(update);
                    }

                    // Delay for visualization
                    try { Thread.sleep(30); } catch (InterruptedException e) { break; }

                    if (result.done) {
                        success = true;
                        break;
                    }
                }

                agent.decayEpsilon();

                EpisodeResult episodeResult = new EpisodeResult(episode, steps, totalReward, success);
                results.add(episodeResult);

                if (success && totalReward > bestReward) {
                    bestReward = totalReward;
                    bestPath = agent.getAttackPath();
                }

                if (onEpisodeComplete != null) {
                    onEpisodeComplete.accept(episodeResult);
                }
            }

            running.set(false);
            if (onTrainingComplete != null) {
                onTrainingComplete.run();
            }
        }, "TrainingThread");

        trainingThread.setDaemon(true);
        trainingThread.start();
    }

    public void pauseTraining() {
        paused.set(true);
    }

    public void resumeTraining() {
        paused.set(false);
    }

    public void stopTraining() {
        running.set(false);
        paused.set(false);
    }

    public void resetTraining() {
        stopTraining();
        results.clear();
        agent.getQTable().clear();
        agent.setEpsilon(1.0);
        bestPath.clear();
        bestReward = Double.NEGATIVE_INFINITY;
        environment.reset();
    }

    public boolean isRunning() { return running.get(); }
    public boolean isPaused() { return paused.get(); }
    public List<EpisodeResult> getResults() { return results; }
    public List<String> getBestPath() { return bestPath; }
    public double getBestReward() { return bestReward; }

    public void setOnStepUpdate(Consumer<StepUpdate> callback) { this.onStepUpdate = callback; }
    public void setOnEpisodeComplete(Consumer<EpisodeResult> callback) { this.onEpisodeComplete = callback; }
    public void setOnTrainingComplete(Runnable callback) { this.onTrainingComplete = callback; }

    /**
     * Data class for per-step UI updates.
     */
    public static class StepUpdate {
        public final int episode;
        public final int step;
        public final String actionDescription;
        public final double reward;
        public final double totalReward;
        public final double epsilon;
        public final Node agentNode;
        public final boolean done;

        public StepUpdate(int episode, int step, String actionDescription,
                          double reward, double totalReward, double epsilon,
                          Node agentNode, boolean done) {
            this.episode = episode;
            this.step = step;
            this.actionDescription = actionDescription;
            this.reward = reward;
            this.totalReward = totalReward;
            this.epsilon = epsilon;
            this.agentNode = agentNode;
            this.done = done;
        }
    }

    /**
     * Data class for episode-level results.
     */
    public static class EpisodeResult {
        public final int episode;
        public final int steps;
        public final double totalReward;
        public final boolean success;

        public EpisodeResult(int episode, int steps, double totalReward, boolean success) {
            this.episode = episode;
            this.steps = steps;
            this.totalReward = totalReward;
            this.success = success;
        }
    }
}
