package com.nettest;

import javafx.animation.*;
import javafx.application.Platform;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.*;
import javafx.scene.effect.DropShadow;
import javafx.scene.effect.Glow;
import javafx.scene.layout.*;
import javafx.scene.paint.*;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.util.*;

/**
 * Main controller building the full cybersecurity simulator dashboard UI.
 * Constructs all panels programmatically (no FXML needed for maximum control).
 */
public class SimulatorController {

    private final Stage stage;
    private final NetworkEnvironment environment;
    private final QTable qTable;
    private final RLAgent agent;
    private TrainingManager trainingManager;

    // Network topology visual elements
    private final Map<String, double[]> nodePositions = new LinkedHashMap<>();
    private final Map<String, Circle> nodeCircles = new LinkedHashMap<>();
    private final Map<String, Label> nodeLabels = new LinkedHashMap<>();
    private Circle agentCircle;
    private Pane topologyPane;

    // Learning table
    private TableView<EpisodeRow> learningTable;
    private ObservableList<EpisodeRow> episodeData;

    // Graph panel
    private GraphPanel graphPanel;

    // Attack path display
    private Label attackPathLabel;

    // Training status display
    private Label statusEpsilon;
    private Label statusEpisode;
    private Label statusAction;
    private Label statusReward;

    // Buttons
    private Button btnStart, btnPause, btnReset, btnShowPath;

    // Glow effects for nodes
    private final Map<String, DropShadow> nodeGlows = new HashMap<>();

    public SimulatorController(Stage stage) {
        this.stage = stage;
        this.environment = new NetworkEnvironment();
        this.qTable = new QTable();
        this.agent = new RLAgent(qTable);
    }

    public void buildAndShow() {
        BorderPane root = new BorderPane();
        root.setStyle("-fx-background-color: linear-gradient(to bottom right, #0d0b1a, #1a0e2e, #0d0b1a);");

        // Title bar
        HBox titleBar = createTitleBar();
        root.setTop(titleBar);

        // Center: Main content
        HBox mainContent = new HBox(12);
        mainContent.setPadding(new Insets(8, 12, 12, 12));

        // Left column: Topology + Attack Path
        VBox leftCol = new VBox(10);
        leftCol.setPrefWidth(480);
        leftCol.getChildren().addAll(createTopologyPanel(), createAttackPathPanel());

        // Center column: Graph + Learning Table
        VBox centerCol = new VBox(10);
        centerCol.setPrefWidth(440);
        centerCol.getChildren().addAll(createGraphPanel(), createLearningTablePanel());

        // Right column: Training Status + Buttons
        VBox rightCol = new VBox(10);
        rightCol.setPrefWidth(280);
        rightCol.getChildren().addAll(createTrainingStatusPanel(), createButtonPanel());

        mainContent.getChildren().addAll(leftCol, centerCol, rightCol);
        HBox.setHgrow(centerCol, Priority.ALWAYS);

        root.setCenter(mainContent);

        Scene scene = new Scene(root, 1260, 780);
        scene.getStylesheets().add("data:text/css," + getGlobalCSS());
        stage.setScene(scene);
        stage.setTitle("NetTest — AI Agent Driven Network Attack Optimization Simulator");
        stage.setMinWidth(1100);
        stage.setMinHeight(700);
        stage.show();

        setupTrainingManager();
    }

    // ─────────────────────────── TITLE BAR ───────────────────────────

    private HBox createTitleBar() {
        HBox bar = new HBox();
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(12, 20, 8, 20));
        bar.setStyle("-fx-background-color: linear-gradient(to right, #12082a, #1e0a3a, #12082a);"
                     + "-fx-border-color: #2a1850; -fx-border-width: 0 0 1 0;");

        Label icon = new Label("⬡");
        icon.setStyle("-fx-text-fill: #9b59b6; -fx-font-size: 28px;");

        Label title = new Label("  NETTEST");
        title.setFont(Font.font("Consolas", FontWeight.BOLD, 24));
        title.setStyle("-fx-text-fill: #c9a0ff;");

        Label subtitle = new Label("  AI Agent Driven Network Attack Optimization Simulator");
        subtitle.setFont(Font.font("Consolas", FontWeight.NORMAL, 12));
        subtitle.setStyle("-fx-text-fill: #7a6a9a;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label ver = new Label("v1.0  RL Engine Active");
        ver.setStyle("-fx-text-fill: #4a3a6a; -fx-font-size: 11px;");

        bar.getChildren().addAll(icon, title, subtitle, spacer, ver);
        return bar;
    }

    // ─────────────────────── NETWORK TOPOLOGY ────────────────────────

    private VBox createTopologyPanel() {
        VBox panel = createStyledPanel("◉ NETWORK TOPOLOGY");

        topologyPane = new Pane();
        topologyPane.setPrefSize(460, 340);
        topologyPane.setMinHeight(340);
        topologyPane.setStyle("-fx-background-color: rgba(8, 5, 20, 0.6); -fx-background-radius: 10;");

        // Define node positions in a diamond/circular layout
        double cx = 230, cy = 170;
        double rx = 140, ry = 110;
        nodePositions.put("PC1", new double[]{cx - rx, cy});       // Left
        nodePositions.put("Server", new double[]{cx, cy - ry});    // Top
        nodePositions.put("Router", new double[]{cx + rx, cy});    // Right
        nodePositions.put("Database", new double[]{cx, cy + ry});  // Bottom

        // Draw edges
        drawEdges(topologyPane);

        // Draw nodes
        for (Node node : environment.getNodes()) {
            drawNode(topologyPane, node);
        }

        // Create agent indicator
        agentCircle = new Circle(8, Color.rgb(0, 255, 100, 0.9));
        agentCircle.setEffect(createGlow(Color.LIME, 0.8));
        double[] startPos = nodePositions.get("PC1");
        agentCircle.setCenterX(startPos[0]);
        agentCircle.setCenterY(startPos[1] - 35);
        topologyPane.getChildren().add(agentCircle);

        // Agent label
        Label agentLabel = new Label("▼ AGENT");
        agentLabel.setStyle("-fx-text-fill: #00ff64; -fx-font-size: 9px; -fx-font-weight: bold;");
        agentLabel.setLayoutX(startPos[0] - 22);
        agentLabel.setLayoutY(startPos[1] - 55);
        agentLabel.setId("agentLabel");
        topologyPane.getChildren().add(agentLabel);

        panel.getChildren().add(topologyPane);
        return panel;
    }

    private void drawEdges(Pane pane) {
        String[][] edges = {
            {"PC1", "Server"}, {"PC1", "Router"},
            {"Server", "Router"}, {"Server", "Database"},
            {"Router", "Database"}
        };
        for (String[] edge : edges) {
            double[] from = nodePositions.get(edge[0]);
            double[] to = nodePositions.get(edge[1]);
            Line line = new Line(from[0], from[1], to[0], to[1]);
            line.setStroke(Color.rgb(80, 50, 140, 0.5));
            line.setStrokeWidth(1.5);
            line.getStrokeDashArray().addAll(6.0, 4.0);

            // Animate dash offset
            Timeline anim = new Timeline(
                new KeyFrame(Duration.ZERO, new KeyValue(line.strokeDashOffsetProperty(), 0)),
                new KeyFrame(Duration.seconds(2), new KeyValue(line.strokeDashOffsetProperty(), 20))
            );
            anim.setCycleCount(Animation.INDEFINITE);
            anim.play();

            pane.getChildren().add(line);
        }
    }

    private void drawNode(Pane pane, Node node) {
        double[] pos = nodePositions.get(node.getName());

        // Outer glow circle
        Circle outer = new Circle(pos[0], pos[1], 32, Color.TRANSPARENT);
        DropShadow glow = createGlow(Color.rgb(138, 43, 226), 0.4);
        outer.setEffect(glow);
        outer.setStroke(Color.rgb(138, 43, 226, 0.4));
        outer.setStrokeWidth(1.5);
        nodeGlows.put(node.getName(), glow);

        // Inner circle
        Circle inner = new Circle(pos[0], pos[1], 24);
        inner.setFill(new RadialGradient(0, 0, 0.5, 0.5, 0.8, true, CycleMethod.NO_CYCLE,
            new Stop(0, Color.rgb(60, 30, 100)),
            new Stop(1, Color.rgb(30, 15, 60))));
        inner.setStroke(Color.rgb(150, 80, 220, 0.7));
        inner.setStrokeWidth(2);
        nodeCircles.put(node.getName(), inner);

        // Node label
        Label label = new Label(node.getName());
        label.setFont(Font.font("Consolas", FontWeight.BOLD, 11));
        label.setStyle("-fx-text-fill: #d4b8ff;");
        label.setLayoutX(pos[0] - 22);
        label.setLayoutY(pos[1] + 34);
        label.setPrefWidth(50);
        label.setAlignment(Pos.CENTER);
        nodeLabels.put(node.getName(), label);

        // Port/vulnerability info
        String info = getNodeInfo(node);
        Label infoLabel = new Label(info);
        infoLabel.setFont(Font.font("Consolas", FontWeight.NORMAL, 8));
        infoLabel.setStyle("-fx-text-fill: #6a5a8a;");
        infoLabel.setLayoutX(pos[0] - 35);
        infoLabel.setLayoutY(pos[1] + 48);
        infoLabel.setPrefWidth(76);
        infoLabel.setAlignment(Pos.CENTER);

        // Icon text inside node
        Label icon = new Label(getNodeIcon(node.getName()));
        icon.setFont(Font.font("Segoe UI Emoji", 16));
        icon.setStyle("-fx-text-fill: #c9a0ff;");
        icon.setLayoutX(pos[0] - 10);
        icon.setLayoutY(pos[1] - 13);

        pane.getChildren().addAll(outer, inner, icon, label, infoLabel);
    }

    private String getNodeIcon(String name) {
        switch (name) {
            case "PC1": return "💻";
            case "Server": return "🖥";
            case "Router": return "📡";
            case "Database": return "🗄";
            default: return "●";
        }
    }

    private String getNodeInfo(Node node) {
        return "Ports:" + node.getOpenPorts().size() + " Cred:" + node.getCredentialStatus();
    }

    // ─────────────────────── ATTACK PATH PANEL ────────────────────────

    private VBox createAttackPathPanel() {
        VBox panel = createStyledPanel("⚡ OPTIMAL ATTACK PATH");
        panel.setPrefHeight(100);

        attackPathLabel = new Label("Train the AI to discover the optimal attack path...");
        attackPathLabel.setStyle("-fx-text-fill: #7a6a9a; -fx-font-size: 12px; -fx-font-family: 'Consolas';");
        attackPathLabel.setWrapText(true);
        attackPathLabel.setPadding(new Insets(5, 10, 5, 10));

        panel.getChildren().add(attackPathLabel);
        return panel;
    }

    // ───────────────────────── GRAPH PANEL ─────────────────────────

    private VBox createGraphPanel() {
        VBox panel = createStyledPanel("📊 TRAINING GRAPHS");
        graphPanel = new GraphPanel(420, 260);
        graphPanel.setTitle("Live Training Progress");
        panel.getChildren().add(graphPanel);
        return panel;
    }

    // ───────────────────── LEARNING TABLE PANEL ────────────────────

    @SuppressWarnings("unchecked")
    private VBox createLearningTablePanel() {
        VBox panel = createStyledPanel("📋 LEARNING RESULTS");
        panel.setPrefHeight(250);

        episodeData = FXCollections.observableArrayList();
        learningTable = new TableView<>(episodeData);
        learningTable.setStyle(
            "-fx-background-color: rgba(10, 8, 25, 0.8);"
            + "-fx-border-color: #2a1850; -fx-border-radius: 8;"
            + "-fx-background-radius: 8;"
        );
        learningTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        TableColumn<EpisodeRow, String> colEp = new TableColumn<>("Episode");
        colEp.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().episode));
        colEp.setStyle("-fx-alignment: CENTER;");

        TableColumn<EpisodeRow, String> colSteps = new TableColumn<>("Steps");
        colSteps.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().steps));
        colSteps.setStyle("-fx-alignment: CENTER;");

        TableColumn<EpisodeRow, String> colReward = new TableColumn<>("Total Reward");
        colReward.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().reward));
        colReward.setStyle("-fx-alignment: CENTER;");

        TableColumn<EpisodeRow, String> colSuccess = new TableColumn<>("Success");
        colSuccess.setCellValueFactory(d -> new SimpleStringProperty(d.getValue().success));
        colSuccess.setStyle("-fx-alignment: CENTER;");

        learningTable.getColumns().addAll(colEp, colSteps, colReward, colSuccess);
        VBox.setVgrow(learningTable, Priority.ALWAYS);

        panel.getChildren().add(learningTable);
        return panel;
    }

    // ───────────────────── TRAINING STATUS PANEL ──────────────────

    private VBox createTrainingStatusPanel() {
        VBox panel = createStyledPanel("🔄 TRAINING STATUS");
        panel.setPrefHeight(240);

        statusEpsilon = createStatusLabel("Exploration Rate", "1.000");
        statusEpisode = createStatusLabel("Current Episode", "0 / 100");
        statusAction = createStatusLabel("Agent Action", "—");
        statusReward = createStatusLabel("Reward Received", "—");

        VBox statusBox = new VBox(6);
        statusBox.setPadding(new Insets(5, 10, 5, 10));
        statusBox.getChildren().addAll(
            createStatusRow("Exploration Rate:", statusEpsilon),
            createStatusRow("Current Episode:", statusEpisode),
            createStatusRow("Agent Action:", statusAction),
            createStatusRow("Reward Received:", statusReward)
        );

        panel.getChildren().add(statusBox);
        return panel;
    }

    private HBox createStatusRow(String labelText, Label valueLabel) {
        HBox row = new HBox(8);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(4, 0, 4, 0));
        row.setStyle("-fx-background-color: rgba(20, 12, 40, 0.6); -fx-background-radius: 6;");

        Label lbl = new Label(labelText);
        lbl.setFont(Font.font("Consolas", FontWeight.NORMAL, 11));
        lbl.setStyle("-fx-text-fill: #8a7aaa;");
        lbl.setPrefWidth(130);
        lbl.setPadding(new Insets(0, 0, 0, 8));

        valueLabel.setPrefWidth(130);
        HBox.setHgrow(valueLabel, Priority.ALWAYS);

        row.getChildren().addAll(lbl, valueLabel);
        return row;
    }

    private Label createStatusLabel(String id, String initial) {
        Label lbl = new Label(initial);
        lbl.setFont(Font.font("Consolas", FontWeight.BOLD, 12));
        lbl.setStyle("-fx-text-fill: #00e0a0;");
        return lbl;
    }

    // ──────────────────────── BUTTON PANEL ─────────────────────────

    private VBox createButtonPanel() {
        VBox panel = createStyledPanel("⚙ CONTROLS");

        VBox btnBox = new VBox(10);
        btnBox.setPadding(new Insets(10));
        btnBox.setAlignment(Pos.CENTER);

        btnStart = createStyledButton("▶  Start Training", "#2ecc71", "#27ae60");
        btnPause = createStyledButton("⏸  Pause Training", "#f39c12", "#e67e22");
        btnReset = createStyledButton("⟲  Reset Simulation", "#e74c3c", "#c0392b");
        btnShowPath = createStyledButton("🛤  Show Optimal Path", "#9b59b6", "#8e44ad");

        btnPause.setDisable(true);

        btnStart.setOnAction(e -> onStartTraining());
        btnPause.setOnAction(e -> onPauseTraining());
        btnReset.setOnAction(e -> onResetSimulation());
        btnShowPath.setOnAction(e -> onShowOptimalPath());

        btnBox.getChildren().addAll(btnStart, btnPause, btnReset, btnShowPath);
        panel.getChildren().add(btnBox);

        // Q-Table size label
        Label qInfo = new Label("Q-Table Entries: 0");
        qInfo.setStyle("-fx-text-fill: #5a4a7a; -fx-font-size: 10px; -fx-font-family: 'Consolas';");
        qInfo.setId("qInfoLabel");
        qInfo.setPadding(new Insets(5, 0, 0, 10));
        panel.getChildren().add(qInfo);

        return panel;
    }

    private Button createStyledButton(String text, String color, String hoverColor) {
        Button btn = new Button(text);
        btn.setPrefWidth(220);
        btn.setPrefHeight(38);
        btn.setFont(Font.font("Consolas", FontWeight.BOLD, 13));
        btn.setStyle(
            "-fx-background-color: " + color + ";"
            + "-fx-text-fill: white;"
            + "-fx-background-radius: 8;"
            + "-fx-cursor: hand;"
            + "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.3), 6, 0, 0, 2);"
        );
        btn.setOnMouseEntered(e -> btn.setStyle(
            "-fx-background-color: " + hoverColor + ";"
            + "-fx-text-fill: white;"
            + "-fx-background-radius: 8;"
            + "-fx-cursor: hand;"
            + "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.5), 10, 0, 0, 3);"
        ));
        btn.setOnMouseExited(e -> btn.setStyle(
            "-fx-background-color: " + color + ";"
            + "-fx-text-fill: white;"
            + "-fx-background-radius: 8;"
            + "-fx-cursor: hand;"
            + "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.3), 6, 0, 0, 2);"
        ));
        return btn;
    }

    // ───────────────────── STYLED PANEL HELPER ────────────────────

    private VBox createStyledPanel(String title) {
        VBox panel = new VBox(6);
        panel.setPadding(new Insets(10, 12, 10, 12));
        panel.setStyle(
            "-fx-background-color: rgba(15, 10, 30, 0.85);"
            + "-fx-background-radius: 12;"
            + "-fx-border-color: rgba(138, 43, 226, 0.3);"
            + "-fx-border-radius: 12;"
            + "-fx-border-width: 1;"
            + "-fx-effect: dropshadow(gaussian, rgba(100, 50, 180, 0.2), 15, 0, 0, 4);"
        );

        Label header = new Label(title);
        header.setFont(Font.font("Consolas", FontWeight.BOLD, 13));
        header.setStyle("-fx-text-fill: #b08adb;");
        header.setPadding(new Insets(0, 0, 4, 0));

        Separator sep = new Separator();
        sep.setStyle("-fx-background-color: #2a1850;");

        panel.getChildren().addAll(header, sep);
        VBox.setVgrow(panel, Priority.ALWAYS);
        return panel;
    }

    private DropShadow createGlow(Color color, double level) {
        DropShadow glow = new DropShadow();
        glow.setColor(color);
        glow.setRadius(15);
        glow.setSpread(level);
        return glow;
    }

    // ───────────────────── TRAINING LOGIC ─────────────────────────

    private void setupTrainingManager() {
        trainingManager = new TrainingManager(environment, agent, 100, 200);

        trainingManager.setOnStepUpdate(update -> {
            Platform.runLater(() -> {
                // Move agent icon
                moveAgentTo(update.agentNode.getName(), update.done);

                // Update status
                statusEpsilon.setText(String.format("%.4f", update.epsilon));
                statusEpisode.setText(update.episode + " / 100");
                statusAction.setText(truncate(update.actionDescription, 28));
                statusReward.setText(String.format("%.1f", update.reward));

                // Color reward
                if (update.reward > 0) {
                    statusReward.setStyle("-fx-text-fill: #00ff88; -fx-font-family: 'Consolas'; -fx-font-weight: bold; -fx-font-size: 12;");
                } else if (update.reward < 0) {
                    statusReward.setStyle("-fx-text-fill: #ff4444; -fx-font-family: 'Consolas'; -fx-font-weight: bold; -fx-font-size: 12;");
                } else {
                    statusReward.setStyle("-fx-text-fill: #00e0a0; -fx-font-family: 'Consolas'; -fx-font-weight: bold; -fx-font-size: 12;");
                }
            });
        });

        trainingManager.setOnEpisodeComplete(result -> {
            Platform.runLater(() -> {
                episodeData.add(new EpisodeRow(
                    String.valueOf(result.episode),
                    String.valueOf(result.steps),
                    String.format("%.1f", result.totalReward),
                    result.success ? "✓ YES" : "✗ NO"
                ));
                learningTable.scrollTo(episodeData.size() - 1);
                graphPanel.addDataPoint(result.totalReward, result.steps);

                // Update Q-table info
                Label qInfo = (Label) stage.getScene().getRoot().lookup("#qInfoLabel");
                if (qInfo != null) {
                    qInfo.setText("Q-Table Entries: " + qTable.size());
                }
            });
        });

        trainingManager.setOnTrainingComplete(() -> {
            Platform.runLater(() -> {
                btnStart.setDisable(false);
                btnStart.setText("▶  Start Training");
                btnPause.setDisable(true);
                showBestPath();
            });
        });
    }

    private void onStartTraining() {
        if (trainingManager.isPaused()) {
            trainingManager.resumeTraining();
            btnStart.setDisable(true);
            btnPause.setDisable(false);
            return;
        }
        btnStart.setDisable(true);
        btnPause.setDisable(false);
        trainingManager.startTraining();
    }

    private void onPauseTraining() {
        trainingManager.pauseTraining();
        btnPause.setDisable(true);
        btnStart.setDisable(false);
        btnStart.setText("▶  Resume Training");
    }

    private void onResetSimulation() {
        trainingManager.resetTraining();
        episodeData.clear();
        graphPanel.clearData();
        attackPathLabel.setText("Train the AI to discover the optimal attack path...");
        attackPathLabel.setStyle("-fx-text-fill: #7a6a9a; -fx-font-size: 12px; -fx-font-family: 'Consolas';");
        statusEpsilon.setText("1.000");
        statusEpisode.setText("0 / 100");
        statusAction.setText("—");
        statusReward.setText("—");
        statusReward.setStyle("-fx-text-fill: #00e0a0; -fx-font-family: 'Consolas'; -fx-font-weight: bold; -fx-font-size: 12;");
        btnStart.setDisable(false);
        btnStart.setText("▶  Start Training");
        btnPause.setDisable(true);

        // Reset node visuals
        for (Map.Entry<String, Circle> entry : nodeCircles.entrySet()) {
            entry.getValue().setStroke(Color.rgb(150, 80, 220, 0.7));
            entry.getValue().setStrokeWidth(2);
        }
        for (Map.Entry<String, DropShadow> entry : nodeGlows.entrySet()) {
            entry.getValue().setColor(Color.rgb(138, 43, 226));
            entry.getValue().setSpread(0.4);
        }

        // Reset agent position
        double[] startPos = nodePositions.get("PC1");
        agentCircle.setCenterX(startPos[0]);
        agentCircle.setCenterY(startPos[1] - 35);

        Label agentLabel = (Label) topologyPane.lookup("#agentLabel");
        if (agentLabel != null) {
            agentLabel.setLayoutX(startPos[0] - 22);
            agentLabel.setLayoutY(startPos[1] - 55);
        }

        Label qInfo = (Label) stage.getScene().getRoot().lookup("#qInfoLabel");
        if (qInfo != null) {
            qInfo.setText("Q-Table Entries: 0");
        }
    }

    private void onShowOptimalPath() {
        showBestPath();
    }

    private void showBestPath() {
        List<String> path = trainingManager.getBestPath();
        if (path.isEmpty()) {
            attackPathLabel.setText("No optimal path discovered yet. Run training first.");
            attackPathLabel.setStyle("-fx-text-fill: #7a6a9a; -fx-font-size: 12px; -fx-font-family: 'Consolas';");
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < path.size(); i++) {
            sb.append(path.get(i));
            if (i < path.size() - 1) sb.append("  →  ");
        }
        attackPathLabel.setText(sb.toString());
        attackPathLabel.setStyle("-fx-text-fill: #00ff88; -fx-font-size: 12px; -fx-font-family: 'Consolas'; -fx-font-weight: bold;");
    }

    /**
     * Animate agent movement to a node.
     */
    private void moveAgentTo(String nodeName, boolean compromised) {
        double[] pos = nodePositions.get(nodeName);
        if (pos == null) return;

        double targetX = pos[0];
        double targetY = pos[1] - 35;

        // Smooth transition
        Timeline move = new Timeline(
            new KeyFrame(Duration.millis(200),
                new KeyValue(agentCircle.centerXProperty(), targetX, Interpolator.EASE_BOTH),
                new KeyValue(agentCircle.centerYProperty(), targetY, Interpolator.EASE_BOTH)
            )
        );
        move.play();

        // Move agent label too
        Label agentLabel = (Label) topologyPane.lookup("#agentLabel");
        if (agentLabel != null) {
            Timeline labelMove = new Timeline(
                new KeyFrame(Duration.millis(200),
                    new KeyValue(agentLabel.layoutXProperty(), targetX - 22, Interpolator.EASE_BOTH),
                    new KeyValue(agentLabel.layoutYProperty(), targetY - 20, Interpolator.EASE_BOTH)
                )
            );
            labelMove.play();
        }

        if (compromised) {
            // Glow the compromised node
            glowNode(nodeName, Color.rgb(0, 255, 100), 0.7);
        }
    }

    private void glowNode(String nodeName, Color color, double spread) {
        Circle circle = nodeCircles.get(nodeName);
        DropShadow glow = nodeGlows.get(nodeName);
        if (circle != null && glow != null) {
            // Pulse animation
            Timeline pulse = new Timeline(
                new KeyFrame(Duration.ZERO,
                    new KeyValue(glow.colorProperty(), color),
                    new KeyValue(glow.spreadProperty(), spread)),
                new KeyFrame(Duration.millis(300),
                    new KeyValue(glow.spreadProperty(), spread + 0.2)),
                new KeyFrame(Duration.millis(600),
                    new KeyValue(glow.spreadProperty(), spread))
            );
            pulse.setCycleCount(3);
            pulse.play();

            circle.setStroke(color);
            circle.setStrokeWidth(3);
        }
    }

    private String truncate(String s, int max) {
        return s.length() > max ? s.substring(0, max) + "…" : s;
    }

    // ────────────────────────── GLOBAL CSS ─────────────────────────

    private String getGlobalCSS() {
        return String.join("",
            ".table-view { -fx-background-color: rgba(10,8,25,0.8); -fx-border-color: %232a1850; }",
            ".table-view .column-header-background { -fx-background-color: rgba(30,15,60,0.9); }",
            ".table-view .column-header .label { -fx-text-fill: %23b08adb; -fx-font-family: 'Consolas'; -fx-font-size: 11px; }",
            ".table-view .table-row-cell { -fx-background-color: rgba(15,10,30,0.7); -fx-border-color: rgba(40,25,70,0.3); }",
            ".table-view .table-row-cell:selected { -fx-background-color: rgba(80,40,140,0.5); }",
            ".table-view .table-cell { -fx-text-fill: %23c9b0ee; -fx-font-family: 'Consolas'; -fx-font-size: 11px; }",
            ".table-view .placeholder .label { -fx-text-fill: %235a4a7a; }",
            ".scroll-bar { -fx-background-color: rgba(20,12,40,0.5); }",
            ".scroll-bar .thumb { -fx-background-color: rgba(100,60,180,0.5); -fx-background-radius: 4; }",
            ".scroll-bar .increment-button, .scroll-bar .decrement-button { -fx-background-color: transparent; }",
            ".scroll-bar .increment-arrow, .scroll-bar .decrement-arrow { -fx-background-color: transparent; -fx-shape: \"\"; -fx-padding: 0; }",
            ".separator .line { -fx-border-color: %232a1850; }"
        );
    }

    // ──────────────────────── DATA CLASSES ─────────────────────────

    public static class EpisodeRow {
        public final String episode, steps, reward, success;
        public EpisodeRow(String episode, String steps, String reward, String success) {
            this.episode = episode;
            this.steps = steps;
            this.reward = reward;
            this.success = success;
        }
    }
}
