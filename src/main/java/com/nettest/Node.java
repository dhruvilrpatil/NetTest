package com.nettest;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents a network node in the simulated vulnerable network.
 * Each node has attributes relevant to cybersecurity simulation.
 */
public class Node {
    private final String name;
    private final List<Integer> openPorts;
    private String credentialStatus; // "weak", "default", "none", "strong"
    private int privilegeLevel;      // 0=none, 1=user, 2=elevated, 3=admin
    private double exploitabilityScore; // 0.0 to 1.0
    private final List<Node> neighbors;
    private boolean portScanned;
    private boolean compromised;
    private boolean loginAttempted;

    public Node(String name, List<Integer> openPorts, String credentialStatus,
                int privilegeLevel, double exploitabilityScore) {
        this.name = name;
        this.openPorts = new ArrayList<>(openPorts);
        this.credentialStatus = credentialStatus;
        this.privilegeLevel = privilegeLevel;
        this.exploitabilityScore = exploitabilityScore;
        this.neighbors = new ArrayList<>();
        this.portScanned = false;
        this.compromised = false;
        this.loginAttempted = false;
    }

    public void addNeighbor(Node neighbor) {
        if (!neighbors.contains(neighbor)) {
            neighbors.add(neighbor);
        }
    }

    public void reset() {
        this.portScanned = false;
        this.compromised = false;
        this.loginAttempted = false;
    }

    // Getters and Setters
    public String getName() { return name; }
    public List<Integer> getOpenPorts() { return openPorts; }
    public String getCredentialStatus() { return credentialStatus; }
    public void setCredentialStatus(String credentialStatus) { this.credentialStatus = credentialStatus; }
    public int getPrivilegeLevel() { return privilegeLevel; }
    public void setPrivilegeLevel(int privilegeLevel) { this.privilegeLevel = privilegeLevel; }
    public double getExploitabilityScore() { return exploitabilityScore; }
    public void setExploitabilityScore(double exploitabilityScore) { this.exploitabilityScore = exploitabilityScore; }
    public List<Node> getNeighbors() { return neighbors; }
    public boolean isPortScanned() { return portScanned; }
    public void setPortScanned(boolean portScanned) { this.portScanned = portScanned; }
    public boolean isCompromised() { return compromised; }
    public void setCompromised(boolean compromised) { this.compromised = compromised; }
    public boolean isLoginAttempted() { return loginAttempted; }
    public void setLoginAttempted(boolean loginAttempted) { this.loginAttempted = loginAttempted; }

    @Override
    public String toString() {
        return name;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Node node = (Node) o;
        return name.equals(node.name);
    }

    @Override
    public int hashCode() {
        return name.hashCode();
    }
}
