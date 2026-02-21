package com.nettest;

import java.util.*;

/**
 * Reinforcement Learning Agent implementing Q-Learning
 * with epsilon-greedy exploration for network attack simulation.
 *
 * Supports 5 DYNAMIC NON-STATIONARY CONDITIONS:
 *  1. Firewall activation after episode 30
 *  2. Server credential patch after 5 exploits
 *  3. IDS triggered by >3 consecutive port scans
 *  4. Exploit success = exploitabilityScore × random(0..1)
 *  5. Honeypot trap on PC1 → Router direct move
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
    public static final double REWARD_HONEYPOT = -20.0;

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
     * Includes IDS and firewall flags so the agent can distinguish environment states.
     */
    public String encodeState(NetworkEnvironment env) {
        StringBuilder sb = new StringBuilder();
        sb.append(currentNode.getName()).append("_");
        sb.append(accessLevel).append("_");
        sb.append(currentNode.isPortScanned() ? "1" : "0").append("_");
        sb.append(currentNode.isCompromised() ? "1" : "0").append("_");
        sb.append(knownCredentials.contains(currentNode.getName()) ? "1" : "0").append("_");
        sb.append(visitedNodes.size()).append("_");
        sb.append(env.isFirewallActive() ? "F" : "f").append("_");
        sb.append(env.isIdsTriggered() ? "I" : "i").append("_");
        sb.append(env.isServerCredentialPatched() ? "P" : "p");
        return sb.toString();
    }

    /**
     * Choose an action using epsilon-greedy strategy.
     */
    public int chooseAction(NetworkEnvironment env) {
        if (random.nextDouble() < epsilon) {
            // Explore: random action
            return random.nextInt(ACTION_COUNT);
        } else {
            // Exploit: best known action
            String state = encodeState(env);
            return qTable.getBestAction(state, ACTION_COUNT);
        }
    }

    /**
     * Execute the chosen action in the environment and return reward.
     */
    public StepResult step(int action, NetworkEnvironment env) {
        String stateBefore = encodeState(env);
        double reward;
        boolean done = false;
        String actionDesc;

        // ── Condition 3: IDS — track consecutive port scans ──
        if (action == ACTION_SCAN_PORT) {
            env.recordPortScan();
        } else {
            env.resetConsecutiveScans();
        }

        switch (action) {
            case ACTION_SCAN_PORT:
                reward = doScanPort();
                actionDesc = "Scan Port @ " + currentNode.getName();
                break;
            case ACTION_ATTEMPT_LOGIN:
                reward = doAttemptLogin(env);
                actionDesc = "Attempt Login @ " + currentNode.getName();
                if (reward == REWARD_ADMIN_ACCESS) {
                    done = true;
                    actionDesc = "ADMIN ACCESS @ " + currentNode.getName();
                }
                break;
            case ACTION_MOVE:
                reward = doMove(env);
                actionDesc = "Move To " + currentNode.getName();
                // Check if honeypot was triggered (reward will be REWARD_HONEYPOT)
                if (reward == REWARD_HONEYPOT) {
                    actionDesc = "⚠ HONEYPOT @ Router → Reset to PC1";
                }
                break;
            case ACTION_EXPLOIT:
                reward = doExploit(env);
                actionDesc = "Exploit Service @ " + currentNode.getName();
                break;
            case ACTION_PRIV_ESCALATION:
                reward = doPrivilegeEscalation(env);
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

        String stateAfter = encodeState(env);

        // Q-Learning update: Q(s,a) = Q(s,a) + alpha * [R + gamma * max Q(s',a') - Q(s,a)]
        double oldQ = qTable.getQ(stateBefore, action);
        double maxNextQ = qTable.getMaxQ(stateAfter, ACTION_COUNT);
        double newQ = oldQ + alpha * (reward + gamma * maxNextQ - oldQ);
        qTable.setQ(stateBefore, action, newQ);

        lastAction = actionDesc;
        lastReward = reward;

        return new StepResult(reward, done, actionDesc);
    }

    // ────────────────────── ACTION IMPLEMENTATIONS ──────────────────────

    /**
     * Scan open ports on the current node.
     */
    private double doScanPort() {
        String key = currentNode.getName();
        if (scannedPorts.contains(key)) {
            return REWARD_INVALID_MOVE;
        }
        scannedPorts.add(key);
        currentNode.setPortScanned(true);
        attackPath.add("Scan " + currentNode.getName());
        return REWARD_SCAN_PORT;
    }

    /**
     * Attempt login on the current node.
     * Condition 2: If server credentials are patched, login on Server always fails with -6.
     */
    private double doAttemptLogin(NetworkEnvironment env) {
        currentNode.setLoginAttempted(true);
        String cred = currentNode.getCredentialStatus();

        // ── Condition 2: Patched server — always fail ──
        if (currentNode.getName().equals("Server") && env.isServerCredentialPatched()) {
            attackPath.add("Login FAIL (patched) " + currentNode.getName());
            return -6.0; // Special penalty for patched server
        }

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

            // Track server exploit for Condition 2
            if (currentNode.getName().equals("Server")) {
                env.recordServerExploit();
            }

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
     * Condition 1: Firewall — Router→Database movement only 40% chance, fail = -8.
     * Condition 5: Honeypot — PC1→Router direct = trap, -20, forced back to PC1.
     */
    private double doMove(NetworkEnvironment env) {
        List<Node> neighbors = currentNode.getNeighbors();
        if (neighbors.isEmpty()) {
            return REWARD_INVALID_MOVE;
        }

        movePointer = movePointer % neighbors.size();
        Node target = neighbors.get(movePointer);
        movePointer++;

        String fromNode = currentNode.getName();

        // ── Condition 5: Honeypot trap — PC1 → Router ──
        if (fromNode.equals("PC1") && target.getName().equals("Router")) {
            // Trigger honeypot
            currentNode = env.getPc1();
            knownCredentials.clear();
            visitedNodes.clear();
            visitedNodes.add("PC1");
            attackPath.add("⚠ HONEYPOT PC1→Router → Back to PC1");
            env.setPreviousNodeName("PC1");
            return REWARD_HONEYPOT;
        }

        // ── Condition 1: Firewall — Router → Database movement restricted ──
        if (env.isFirewallActive() && fromNode.equals("Router") && target.getName().equals("Database")) {
            if (random.nextDouble() > 0.4) {
                // Movement blocked by firewall
                attackPath.add("Move BLOCKED (Firewall) Router→Database");
                return -8.0; // Enhanced penalty under firewall
            }
        }

        env.setPreviousNodeName(fromNode);
        currentNode = target;
        visitedNodes.add(target.getName());
        attackPath.add("Move " + target.getName());
        return -1.0; // Small cost for movement
    }

    /**
     * Exploit a service on the current node.
     * Condition 4: ExploitSuccessProbability = exploitabilityScore × random(0..1)
     * Condition 1: Firewall active → successful exploit reward +5 bonus
     */
    private double doExploit(NetworkEnvironment env) {
        if (!currentNode.isPortScanned()) {
            return REWARD_INVALID_MOVE;
        }
        if (currentNode.isCompromised()) {
            return REWARD_INVALID_MOVE;
        }

        // ── Condition 4: Exploit success = exploitabilityScore × random ──
        double exploitChance = currentNode.getExploitabilityScore() * random.nextDouble();

        if (exploitChance > 0.35) { // Threshold for success
            currentNode.setCompromised(true);
            knownCredentials.add(currentNode.getName());
            if (accessLevel < 2) accessLevel = 2;
            attackPath.add("Exploit " + currentNode.getName());

            // Track server exploit for Condition 2
            if (currentNode.getName().equals("Server")) {
                env.recordServerExploit();
            }

            double reward = REWARD_SUCCESSFUL_LOGIN;

            // ── Condition 1: Firewall active → exploit reward bonus ──
            if (env.isFirewallActive()) {
                reward += 5.0;
            }

            return reward;
        } else {
            return REWARD_FAILED_LOGIN;
        }
    }

    /**
     * Attempt privilege escalation on the current node.
     * Condition 3: IDS triggered → escalation success probability -40%, penalty -4.
     */
    private double doPrivilegeEscalation(NetworkEnvironment env) {
        if (!currentNode.isCompromised()) {
            return REWARD_INVALID_MOVE;
        }
        if (accessLevel >= 3) {
            return REWARD_INVALID_MOVE;
        }

        double escalationChance;
        if (currentNode.getName().equals("Router") && currentNode.getCredentialStatus().equals("none")) {
            escalationChance = 0.8;
        } else if (currentNode.getName().equals("Database")) {
            escalationChance = 0.7;
        } else {
            escalationChance = 0.5;
        }

        // ── Condition 3: IDS — reduce escalation success by 40% ──
        if (env.isIdsTriggered()) {
            escalationChance *= 0.6; // 40% reduction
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
            double penalty = REWARD_FAILED_LOGIN;
            // ── Condition 3: IDS — extra -4 penalty ──
            if (env.isIdsTriggered()) {
                penalty -= 4.0;
            }
            return penalty;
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
