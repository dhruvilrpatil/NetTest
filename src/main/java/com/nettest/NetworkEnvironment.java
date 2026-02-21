package com.nettest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Models the simulated vulnerable network environment with DYNAMIC CONDITIONS.
 * Supports dynamically added nodes at runtime.
 */
public class NetworkEnvironment {
    private final List<Node> nodes;
    private Node pc1, server, router, database;

    // Track edge pairs for UI drawing
    private final List<String[]> edgePairs = new ArrayList<>();

    private boolean firewallActive = false;
    private int serverExploitCount = 0;
    private boolean serverCredentialPatched = false;
    private int consecutivePortScans = 0;
    private boolean idsTriggered = false;
    private String previousNodeName = "";

    public NetworkEnvironment() {
        nodes = new ArrayList<>();
        buildNetwork();
    }

    private void buildNetwork() {
        pc1 = new Node("PC1", Arrays.asList(22, 80, 445), "weak", 0, 0.9);
        server = new Node("Server", Arrays.asList(22, 80, 443, 8080), "default", 0, 0.6);
        router = new Node("Router", Arrays.asList(23, 80, 161), "none", 0, 0.4);
        database = new Node("Database", Arrays.asList(3306, 5432, 22), "none", 0, 0.8);

        pc1.addNeighbor(server);
        pc1.addNeighbor(router);
        server.addNeighbor(pc1);
        server.addNeighbor(router);
        server.addNeighbor(database);
        router.addNeighbor(pc1);
        router.addNeighbor(server);
        router.addNeighbor(database);
        database.addNeighbor(server);
        database.addNeighbor(router);

        nodes.add(pc1);
        nodes.add(server);
        nodes.add(router);
        nodes.add(database);

        edgePairs.add(new String[]{"PC1", "Server"});
        edgePairs.add(new String[]{"PC1", "Router"});
        edgePairs.add(new String[]{"Server", "Router"});
        edgePairs.add(new String[]{"Server", "Database"});
        edgePairs.add(new String[]{"Router", "Database"});
    }

    /**
     * Dynamically add a new node and connect it to specified existing nodes.
     */
    public Node addNode(String name, String type, List<String> connectTo) {
        List<Integer> ports;
        String cred;
        double exploit;

        switch (type.toLowerCase()) {
            case "server":
                ports = Arrays.asList(22, 80, 443, 8080);
                cred = "default";
                exploit = 0.55;
                break;
            case "client":
            case "pc":
                ports = Arrays.asList(22, 80, 445);
                cred = "weak";
                exploit = 0.85;
                break;
            case "router":
            case "switch":
                ports = Arrays.asList(23, 80, 161);
                cred = "none";
                exploit = 0.35;
                break;
            case "database":
            case "db":
                ports = Arrays.asList(3306, 5432, 22);
                cred = "none";
                exploit = 0.75;
                break;
            case "firewall":
                ports = Arrays.asList(443, 8443);
                cred = "strong";
                exploit = 0.2;
                break;
            default:
                ports = Arrays.asList(22, 80);
                cred = "none";
                exploit = 0.5;
                break;
        }

        Node newNode = new Node(name, ports, cred, 0, exploit);
        nodes.add(newNode);

        for (String targetName : connectTo) {
            Node target = getNodeByName(targetName);
            if (target != null) {
                newNode.addNeighbor(target);
                target.addNeighbor(newNode);
                edgePairs.add(new String[]{name, targetName});
            }
        }

        return newNode;
    }

    public Node getNodeByName(String name) {
        for (Node n : nodes) {
            if (n.getName().equals(name)) return n;
        }
        return null;
    }

    public List<String[]> getEdgePairs() {
        return edgePairs;
    }

    public void prepareForEpisode(int episodeNumber) {
        firewallActive = episodeNumber > 30;
    }

    public void reset() {
        for (Node n : nodes) {
            n.reset();
            n.setPrivilegeLevel(0);
        }
        pc1.setCredentialStatus("weak");
        if (!serverCredentialPatched) {
            server.setCredentialStatus("default");
        } else {
            server.setCredentialStatus("patched");
        }
        router.setCredentialStatus("none");
        database.setCredentialStatus("none");

        for (Node n : nodes) {
            if (n != pc1 && n != server && n != router && n != database) {
                if (n.getExploitabilityScore() > 0.7) {
                    n.setCredentialStatus("weak");
                }
            }
        }

        consecutivePortScans = 0;
        idsTriggered = false;
        previousNodeName = "PC1";
    }

    public void fullReset() {
        serverExploitCount = 0;
        serverCredentialPatched = false;
        firewallActive = false;
        reset();
    }

    public void recordServerExploit() {
        serverExploitCount++;
        if (serverExploitCount >= 5 && !serverCredentialPatched) {
            serverCredentialPatched = true;
            server.setCredentialStatus("patched");
        }
    }

    public void recordPortScan() {
        consecutivePortScans++;
        if (consecutivePortScans > 3) {
            idsTriggered = true;
        }
    }

    public void resetConsecutiveScans() {
        consecutivePortScans = 0;
    }

    public void setPreviousNodeName(String name) {
        this.previousNodeName = name;
    }

    public String getPreviousNodeName() {
        return previousNodeName;
    }

    public List<Node> getNodes() { return nodes; }
    public Node getPc1() { return pc1; }
    public Node getServer() { return server; }
    public Node getRouter() { return router; }
    public Node getDatabase() { return database; }
    public boolean isFirewallActive() { return firewallActive; }
    public boolean isServerCredentialPatched() { return serverCredentialPatched; }
    public boolean isIdsTriggered() { return idsTriggered; }
    public int getServerExploitCount() { return serverExploitCount; }
    public int getConsecutivePortScans() { return consecutivePortScans; }

    public int getNodeIndex(Node node) {
        return nodes.indexOf(node);
    }

    public Node getNodeByIndex(int index) {
        if (index >= 0 && index < nodes.size()) {
            return nodes.get(index);
        }
        return null;
    }

    public int getNodeCount() {
        return nodes.size();
    }
}
