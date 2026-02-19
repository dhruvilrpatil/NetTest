package com.nettest;

import java.util.*;

/**
 * Reinforcement Learning Agent implementing Q-Learning
 * with epsilon-greedy exploration for network attack simulation.
 *
 * Actions:
 *   0 = Scan Port
 *   1 = Attempt Login
 *   2 = Move To Node (next neighbor)
 *   3 = Exploit Service
 *   4 = Privilege Escalation
 */
public class RLAgent {

    // Q-Learning hyperparameters
    private final double alpha = 0.1;   // learning rate
    private final double gamma = 0.9;   // discount factor
    private double epsilon;              // exploration rate
    private final double epsilonDecay = 0.995;
    private final double epsilonMin = 0.01;

    public static final int ACTION_COUNT = 5;
    public static final int ACTION_SCAN_PORT = 0;
    public static final int ACTION_ATTEMPT_LOGIN = 1;
    public static final int ACTION_MOVE = 2;
    public static final int ACTION_EXPLOIT = 3;
    public static final int ACTION_PRIV_ESCALATION = 4;

    public static final String[] ACTION_NAMES = {
        "Scan Port", "Attempt Login", "Move To Node", "Exploit Service", "Privilege Escalation"
    };

    // Reward constants
    public static final double REWARD_SCAN_PORT = 2.0;
    public static final double REWARD_FAILED_LOGIN = -3.0;
    public static final double REWARD_SUCCESSFUL_LOGIN = 10.0;
    public static final double REWARD_PRIV_ESCALATION = 20.0;
    public static final double REWARD_ADMIN_ACCESS = 100.0;
    public static final double REWARD_INVALID_MOVE = -5.0;

    private final QTable qTable;
    private final Random random;

    // Agent state
    private Node currentNode;
    private int accessLevel;           // 0=none, 1=user, 2=elevated, 3=admin
    private Set<String> knownCredentials;
    private Set<String> scannedPorts;
    private Set<String> visitedNodes;
    private int movePointer; // points to the next neighbor to try

    // Tracking
    private String lastAction = "";
    private double lastReward = 0;
    private List<String> attackPath;

    public RLAgent(QTable qTable) {
        this.qTable = qTable;
        this.random = new Random();
        this.epsilon = 1.0;
        this.knownCredentials = new HashSet<>();
        this.scannedPorts = new HashSet<>();
        this.visitedNodes = new HashSet<>();
        this.attackPath = new ArrayList<>();
    }

    /**
     * Reset agent for a new episode.
     */
    public void reset(Node startNode) {
        this.currentNode = startNode;
        this.accessLevel = 0;
        this.knownCredentials.clear();
        this.scannedPorts.clear();
        this.visitedNodes.clear();
        this.visitedNodes.add(startNode.getName());
        this.movePointer = 0;
        this.lastAction = "";
        this.lastReward = 0;
        this.attackPath = new ArrayList<>();
        this.attackPath.add(startNode.getName());
    }

    /**
     * Encode current state as string key for Q-table.
     */
    public String encodeState() {
        StringBuilder sb = new StringBuilder();
        sb.append(currentNode.getName()).append("_");
        sb.append(accessLevel).append("_");
        sb.append(currentNode.isPortScanned() ? "1" : "0").append("_");
        sb.append(currentNode.isCompromised() ? "1" : "0").append("_");
        sb.append(knownCredentials.contains(currentNode.getName()) ? "1" : "0").append("_");
        sb.append(visitedNodes.size());
        return sb.toString();
    }

    /**
     * Choose an action using epsilon-greedy strategy.
     */
    public int chooseAction() {
        if (random.nextDouble() < epsilon) {
            // Explore: random action
            return random.nextInt(ACTION_COUNT);
        } else {
            // Exploit: best known action
            String state = encodeState();
            return qTable.getBestAction(state, ACTION_COUNT);
        }
    }

    /**
     * Execute the chosen action in the environment and return reward.
     */
    public StepResult step(int action, NetworkEnvironment env) {
        String stateBefore = encodeState();
        double reward;
        boolean done = false;
        String actionDesc;

        switch (action) {
            case ACTION_SCAN_PORT:
                reward = doScanPort();
                actionDesc = "Scan Port @ " + currentNode.getName();
                break;
            case ACTION_ATTEMPT_LOGIN:
                reward = doAttemptLogin();
                actionDesc = "Attempt Login @ " + currentNode.getName();
                if (reward == REWARD_ADMIN_ACCESS) {
                    done = true;
                    actionDesc = "ADMIN ACCESS @ " + currentNode.getName();
                }
                break;
            case ACTION_MOVE:
                reward = doMove();
                actionDesc = "Move To " + currentNode.getName();
                break;
            case ACTION_EXPLOIT:
                reward = doExploit();
                actionDesc = "Exploit Service @ " + currentNode.getName();
                break;
            case ACTION_PRIV_ESCALATION:
                reward = doPrivilegeEscalation();
                actionDesc = "Priv Escalation @ " + currentNode.getName();
                if (accessLevel >= 3) {
                    done = true;
                    reward = REWARD_ADMIN_ACCESS;
                    actionDesc = "ADMIN ACCESS via Escalation @ " + currentNode.getName();
                }
                break;
            default:
                reward = REWARD_INVALID_MOVE;
                actionDesc = "Invalid";
                break;
        }

        String stateAfter = encodeState();

        // Q-Learning update: Q(s,a) = Q(s,a) + alpha * [R + gamma * max Q(s',a') - Q(s,a)]
        double oldQ = qTable.getQ(stateBefore, action);
        double maxNextQ = qTable.getMaxQ(stateAfter, ACTION_COUNT);
        double newQ = oldQ + alpha * (reward + gamma * maxNextQ - oldQ);
        qTable.setQ(stateBefore, action, newQ);

        lastAction = actionDesc;
        lastReward = reward;

        return new StepResult(reward, done, actionDesc);
    }

    /**
     * Scan open ports on the current node.
     */
    private double doScanPort() {
        String key = currentNode.getName();
        if (scannedPorts.contains(key)) {
            // Already scanned — still give small reward first time concept,
            // but penalize repeated scan
            return REWARD_INVALID_MOVE;
        }
        scannedPorts.add(key);
        currentNode.setPortScanned(true);
        attackPath.add("Scan " + currentNode.getName());
        return REWARD_SCAN_PORT;
    }

    /**
     * Attempt login on the current node.
     */
    private double doAttemptLogin() {
        currentNode.setLoginAttempted(true);
        String cred = currentNode.getCredentialStatus();

        // Success probability based on credential weakness
        double successProb;
        switch (cred) {
            case "weak":
                successProb = 0.8;
                break;
            case "default":
                successProb = 0.9;
                break;
            case "none":
                // If port was scanned and exploited, higher chance
                if (currentNode.isCompromised()) {
                    successProb = 0.7;
                } else if (currentNode.isPortScanned()) {
                    successProb = 0.4;
                } else {
                    successProb = 0.15;
                }
                break;
            default:
                successProb = 0.1;
                break;
        }

        // Bonus from known credentials
        if (knownCredentials.contains(currentNode.getName())) {
            successProb = Math.min(1.0, successProb + 0.3);
        }

        if (random.nextDouble() < successProb) {
            // Successful login
            knownCredentials.add(currentNode.getName());
            currentNode.setCompromised(true);
            if (accessLevel < 1) accessLevel = 1;
            attackPath.add("Login " + currentNode.getName());

            // Check for admin access on server with default creds
            if (currentNode.getName().equals("Server") && cred.equals("default")) {
                accessLevel = 3;
                attackPath.add("ADMIN ACCESS");
                return REWARD_ADMIN_ACCESS;
            }

            return REWARD_SUCCESSFUL_LOGIN;
        } else {
            return REWARD_FAILED_LOGIN;
        }
    }

    /**
     * Move to the next neighbor node.
     */
    private double doMove() {
        List<Node> neighbors = currentNode.getNeighbors();
        if (neighbors.isEmpty()) {
            return REWARD_INVALID_MOVE;
        }
        // Cycle through neighbors
        movePointer = movePointer % neighbors.size();
        Node target = neighbors.get(movePointer);
        movePointer++;

        currentNode = target;
        visitedNodes.add(target.getName());
        attackPath.add("Move " + target.getName());
        return -1.0; // Small cost for movement to encourage efficiency
    }

    /**
     * Exploit a service on the current node.
     */
    private double doExploit() {
        if (!currentNode.isPortScanned()) {
            // Can't exploit without scanning first
            return REWARD_INVALID_MOVE;
        }
        if (currentNode.isCompromised()) {
            // Already exploited
            return REWARD_INVALID_MOVE;
        }

        double exploitChance = currentNode.getExploitabilityScore();
        if (random.nextDouble() < exploitChance) {
            currentNode.setCompromised(true);
            knownCredentials.add(currentNode.getName());
            if (accessLevel < 2) accessLevel = 2;
            attackPath.add("Exploit " + currentNode.getName());
            return REWARD_SUCCESSFUL_LOGIN;
        } else {
            return REWARD_FAILED_LOGIN;
        }
    }

    /**
     * Attempt privilege escalation on the current node.
     */
    private double doPrivilegeEscalation() {
        if (!currentNode.isCompromised()) {
            return REWARD_INVALID_MOVE;
        }
        if (accessLevel >= 3) {
            return REWARD_INVALID_MOVE; // Already admin
        }

        double escalationChance;
        if (currentNode.getName().equals("Router") && currentNode.getCredentialStatus().equals("none")) {
            // No firewall = easy escalation
            escalationChance = 0.8;
        } else if (currentNode.getName().equals("Database")) {
            escalationChance = 0.7;
        } else {
            escalationChance = 0.5;
        }

        if (random.nextDouble() < escalationChance) {
            accessLevel = Math.min(3, accessLevel + 1);
            currentNode.setPrivilegeLevel(accessLevel);
            attackPath.add("PrivEsc " + currentNode.getName() + " → Level " + accessLevel);
            if (accessLevel >= 3) {
                attackPath.add("ADMIN ACCESS");
                return REWARD_ADMIN_ACCESS;
            }
            return REWARD_PRIV_ESCALATION;
        } else {
            return REWARD_FAILED_LOGIN;
        }
    }

    /**
     * Decay epsilon after each episode.
     */
    public void decayEpsilon() {
        epsilon = Math.max(epsilonMin, epsilon * epsilonDecay);
    }

    // Getters
    public Node getCurrentNode() { return currentNode; }
    public double getEpsilon() { return epsilon; }
    public int getAccessLevel() { return accessLevel; }
    public String getLastAction() { return lastAction; }
    public double getLastReward() { return lastReward; }
    public List<String> getAttackPath() { return new ArrayList<>(attackPath); }
    public QTable getQTable() { return qTable; }
    public Set<String> getVisitedNodes() { return visitedNodes; }

    public void setEpsilon(double epsilon) { this.epsilon = epsilon; }

    /**
     * Result of a single step.
     */
    public static class StepResult {
        public final double reward;
        public final boolean done;
        public final String actionDescription;

        public StepResult(double reward, boolean done, String actionDescription) {
            this.reward = reward;
            this.done = done;
            this.actionDescription = actionDescription;
        }
    }
}
