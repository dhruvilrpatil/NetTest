package com.nettest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Models the simulated vulnerable network environment.
 * Contains all network nodes and their connections (graph structure).
 */
public class NetworkEnvironment {
    private final List<Node> nodes;
    private Node pc1, server, router, database;

    public NetworkEnvironment() {
        nodes = new ArrayList<>();
        buildNetwork();
    }

    private void buildNetwork() {
        // Create nodes with vulnerabilities
        pc1 = new Node("PC1", Arrays.asList(22, 80, 445), "weak", 0, 0.7);
        server = new Node("Server", Arrays.asList(22, 80, 443, 8080), "default", 0, 0.8);
        router = new Node("Router", Arrays.asList(23, 80, 161), "none", 0, 0.6);
        database = new Node("Database", Arrays.asList(3306, 5432, 22), "none", 0, 0.9);

        // Build graph: edges (bidirectional adjacency)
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
    }

    /**
     * Reset all nodes to initial state for a new episode.
     */
    public void reset() {
        for (Node n : nodes) {
            n.reset();
            // Reset privilege levels
            n.setPrivilegeLevel(0);
        }
        // Reset credential statuses
        pc1.setCredentialStatus("weak");
        server.setCredentialStatus("default");
        router.setCredentialStatus("none");
        database.setCredentialStatus("none");
    }

    public List<Node> getNodes() { return nodes; }
    public Node getPc1() { return pc1; }
    public Node getServer() { return server; }
    public Node getRouter() { return router; }
    public Node getDatabase() { return database; }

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
