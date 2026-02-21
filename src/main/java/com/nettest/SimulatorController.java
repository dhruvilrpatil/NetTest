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
 * Color palette: #000000, #CFFFE2, #A2D5C6, #F6F6F6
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
    private String lastAgentNodeName = "PC1";
    private Timeline currentAgentAnimation;
    private Timeline currentLabelAnimation;

    // Learning table
    private TableView<EpisodeRow> learningTable;
    private ObservableList<EpisodeRow> episodeData;

    // Error/crash report log
    private TextArea reportLog;

    // AI Ollama panels
    private TextArea aiAnalysisOutput;
    private TextArea aiChatOutput;
    private TextField aiChatInput;
    private Button btnAnalyze, btnChatSend;
    private Label ollamaStatus;

    // Graph panel
    private GraphPanel graphPanel;

    // Attack path display
    private TextArea attackPathArea;

    // Training status display
    private Label statusEpsilon;
    private Label statusEpisode;
    private Label statusAction;
    private Label statusReward;

    // Dynamic condition indicators
    private Label statusFirewall;
    private Label statusIDS;
    private Label statusPatched;

    // Buttons
    private Button btnStart, btnPause, btnReset, btnShowPath;

    // Speed & config controls
    private Slider speedSlider;
    private Label speedLabel;
    private TextField episodesField;
    private TextField maxStepsField;

    // Q-Table statistics
    private Label qSizeLabel, qCoverageLabel, qTopActionLabel;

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
        root.setStyle("-fx-background-color: linear-gradient(to bottom right, #000000, #080c0a, #000000);");

        // Title bar
        HBox titleBar = createTitleBar();
        root.setTop(titleBar);

        // Center: Main content
        HBox mainContent = new HBox(12);
        mainContent.setPadding(new Insets(8, 12, 12, 12));

        // Left column: Topology + Attack Path + Add Node
        VBox leftCol = new VBox(10);
        leftCol.setPrefWidth(480);
        leftCol.setMinHeight(Region.USE_PREF_SIZE);
        leftCol.getChildren().addAll(createTopologyPanel(), createAttackPathPanel(), createAddNodePanel());
        ScrollPane leftScroll = createTransparentScrollPane(leftCol);
        leftScroll.setPrefWidth(490);

        // Center column: Graph + Learning Table + Q-Table Stats + Report
        VBox centerCol = new VBox(10);
        centerCol.setPrefWidth(440);
        centerCol.setMinHeight(Region.USE_PREF_SIZE);
        centerCol.getChildren().addAll(createGraphPanel(), createLearningTablePanel(), createQTableStatsPanel(), createReportPanel());
        ScrollPane centerScroll = createTransparentScrollPane(centerCol);
        centerScroll.setPrefWidth(450);

        // Right column: Training Status + Dynamic Conditions + Buttons + AI
        VBox rightCol = new VBox(10);
        rightCol.setPrefWidth(300);
        rightCol.setMinHeight(Region.USE_PREF_SIZE);
        rightCol.getChildren().addAll(createTrainingStatusPanel(), createDynamicConditionsPanel(), createButtonPanel(), createAIPanel());
        ScrollPane rightScroll = createTransparentScrollPane(rightCol);
        rightScroll.setPrefWidth(310);

        mainContent.getChildren().addAll(leftScroll, centerScroll, rightScroll);
        HBox.setHgrow(centerScroll, Priority.ALWAYS);

        root.setCenter(mainContent);

        root.setMinWidth(1200);
        root.setMinHeight(780);

        // Wrap in root ScrollPane for full-page scrollability
        ScrollPane rootScroll = new ScrollPane(root);
        rootScroll.setFitToWidth(true);
        rootScroll.setFitToHeight(true);
        rootScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        rootScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        rootScroll.getStyleClass().add("transparent-scroll");
        rootScroll.setStyle("-fx-background: linear-gradient(to bottom right, #000000, #080c0a, #000000);"
            + "-fx-background-color: linear-gradient(to bottom right, #000000, #080c0a, #000000);");

        Scene scene = new Scene(rootScroll, 1340, 900);
        scene.getStylesheets().add("data:text/css," + getGlobalCSS());
        stage.setScene(scene);
        stage.setTitle("NetTest \u2014 AI Agent Driven Network Attack Optimization Simulator");
        stage.setMinWidth(1200);
        stage.setMinHeight(800);
        stage.show();

        setupTrainingManager();
        checkOllamaConnection();
    }

    // ─────────────────────────── TITLE BAR ───────────────────────────

    private HBox createTitleBar() {
        HBox bar = new HBox();
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.setPadding(new Insets(12, 20, 8, 20));
        bar.setStyle("-fx-background-color: linear-gradient(to right, #000000, #0a0f0d, #000000);"
                     + "-fx-border-color: #A2D5C6; -fx-border-width: 0 0 1 0;");

        Label icon = new Label("\u2b21");
        icon.setStyle("-fx-text-fill: #A2D5C6; -fx-font-size: 28px;");

        Label title = new Label("  NETTEST");
        title.setFont(Font.font("Google Sans Flex", FontWeight.BOLD, 24));
        title.setStyle("-fx-text-fill: #CFFFE2;");

        Label subtitle = new Label("  AI Agent Driven Network Attack Optimization Simulator");
        subtitle.setFont(Font.font("Google Sans Flex", FontWeight.NORMAL, 12));
        subtitle.setStyle("-fx-text-fill: #A2D5C6;");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label ver = new Label("v1.0  RL Engine Active");
        ver.setStyle("-fx-text-fill: #5a8a78; -fx-font-size: 11px;");

        bar.getChildren().addAll(icon, title, subtitle, spacer, ver);
        return bar;
    }

    // ─────────────────────── NETWORK TOPOLOGY ────────────────────────

    private VBox createTopologyPanel() {
        VBox panel = createStyledPanel("\u25c9 NETWORK TOPOLOGY");

        topologyPane = new Pane();
        topologyPane.setPrefSize(460, 340);
        topologyPane.setMinHeight(340);
        topologyPane.setStyle("-fx-background-color: rgba(0, 0, 0, 0.6); -fx-background-radius: 10;");

        // Define node positions in a diamond/circular layout
        double cx = 230, cy = 170;
        double rx = 140, ry = 110;
        nodePositions.put("PC1", new double[]{cx - rx, cy});
        nodePositions.put("Server", new double[]{cx, cy - ry});
        nodePositions.put("Router", new double[]{cx + rx, cy});
        nodePositions.put("Database", new double[]{cx, cy + ry});

        // Draw edges
        drawEdges(topologyPane);

        // Draw nodes
        for (Node node : environment.getNodes()) {
            drawNode(topologyPane, node);
        }

        // Create agent indicator
        agentCircle = new Circle(8, Color.web("#CFFFE2", 0.9));
        agentCircle.setEffect(createGlow(Color.web("#CFFFE2"), 0.8));
        double[] startPos = nodePositions.get("PC1");
        agentCircle.setCenterX(startPos[0]);
        agentCircle.setCenterY(startPos[1] - 35);
        topologyPane.getChildren().add(agentCircle);

        // Agent label
        Label agentLabel = new Label("\u25bc AGENT");
        agentLabel.setStyle("-fx-text-fill: #CFFFE2; -fx-font-size: 9px; -fx-font-weight: bold;");
        agentLabel.setLayoutX(startPos[0] - 22);
        agentLabel.setLayoutY(startPos[1] - 55);
        agentLabel.setId("agentLabel");
        topologyPane.getChildren().add(agentLabel);

        panel.getChildren().add(topologyPane);
        return panel;
    }

    private void drawEdges(Pane pane) {
        List<String[]> edges = environment.getEdgePairs();
        for (String[] edge : edges) {
            double[] from = nodePositions.get(edge[0]);
            double[] to = nodePositions.get(edge[1]);
            if (from == null || to == null) continue;
            Line line = new Line(from[0], from[1], to[0], to[1]);
            line.setStroke(Color.web("#A2D5C6", 0.35));
            line.setStrokeWidth(1.5);
            line.getStrokeDashArray().addAll(6.0, 4.0);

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
        DropShadow glow = createGlow(Color.web("#A2D5C6"), 0.4);
        outer.setEffect(glow);
        outer.setStroke(Color.web("#A2D5C6", 0.4));
        outer.setStrokeWidth(1.5);
        nodeGlows.put(node.getName(), glow);

        // Inner circle
        Circle inner = new Circle(pos[0], pos[1], 24);
        inner.setFill(new RadialGradient(0, 0, 0.5, 0.5, 0.8, true, CycleMethod.NO_CYCLE,
            new Stop(0, Color.rgb(20, 45, 35)),
            new Stop(1, Color.rgb(8, 20, 15))));
        inner.setStroke(Color.web("#A2D5C6", 0.7));
        inner.setStrokeWidth(2);
        nodeCircles.put(node.getName(), inner);

        // Node label
        Label label = new Label(node.getName());
        label.setFont(Font.font("Google Sans Flex", FontWeight.BOLD, 11));
        label.setStyle("-fx-text-fill: #CFFFE2;");
        label.setLayoutX(pos[0] - 22);
        label.setLayoutY(pos[1] + 34);
        label.setPrefWidth(50);
        label.setAlignment(Pos.CENTER);
        nodeLabels.put(node.getName(), label);

        // Port/vulnerability info
        String info = getNodeInfo(node);
        Label infoLabel = new Label(info);
        infoLabel.setFont(Font.font("Google Sans Flex", FontWeight.NORMAL, 8));
        infoLabel.setStyle("-fx-text-fill: #5a8a78;");
        infoLabel.setLayoutX(pos[0] - 35);
        infoLabel.setLayoutY(pos[1] + 48);
        infoLabel.setPrefWidth(76);
        infoLabel.setAlignment(Pos.CENTER);

        // Icon text inside node
        Label icon = new Label(getNodeIcon(node.getName()));
        icon.setFont(Font.font("Segoe UI Emoji", 16));
        icon.setStyle("-fx-text-fill: #CFFFE2;");
        icon.setLayoutX(pos[0] - 10);
        icon.setLayoutY(pos[1] - 13);

        pane.getChildren().addAll(outer, inner, icon, label, infoLabel);
    }

    private String getNodeIcon(String name) {
        String lower = name.toLowerCase();
        if (lower.contains("pc") || lower.contains("client")) return "\uD83D\uDCBB";
        if (lower.contains("server")) return "\uD83D\uDDA5";
        if (lower.contains("router") || lower.contains("switch")) return "\uD83D\uDCE1";
        if (lower.contains("database") || lower.contains("db")) return "\uD83D\uDDC4";
        if (lower.contains("firewall")) return "\uD83D\uDEE1";
        return "\u25CF";
    }

    private String getNodeInfo(Node node) {
        return "Ports:" + node.getOpenPorts().size() + " Cred:" + node.getCredentialStatus();
    }

    // ─────────────────────── ATTACK PATH PANEL ────────────────────────

    private VBox createAttackPathPanel() {
        VBox panel = createStyledPanel("\u26A1 OPTIMAL ATTACK PATH");
        panel.setPrefHeight(140);

        attackPathArea = new TextArea("Train the AI to discover the optimal attack path...");
        attackPathArea.setEditable(false);
        attackPathArea.setWrapText(true);
        attackPathArea.setPrefRowCount(3);
        attackPathArea.setPrefHeight(95);
        attackPathArea.setStyle(
            "-fx-control-inner-background: rgba(0,0,0,0.8);"
            + "-fx-text-fill: #A2D5C6;"
            + "-fx-font-family: 'Google Sans Flex';"
            + "-fx-font-size: 12px;"
            + "-fx-border-color: rgba(162,213,198,0.3); -fx-border-radius: 6;"
            + "-fx-background-radius: 6;"
        );

        panel.getChildren().add(attackPathArea);
        return panel;
    }

    // ─────────────────── ADD NODE PANEL ────────────────────────

    @SuppressWarnings("unchecked")
    private VBox createAddNodePanel() {
        VBox panel = createStyledPanel("\u2795 ADD NETWORK NODE");
        panel.setPrefHeight(160);

        HBox row1 = new HBox(8);
        row1.setAlignment(Pos.CENTER_LEFT);
        row1.setPadding(new Insets(4, 8, 4, 8));

        Label nameLbl = new Label("Name:");
        nameLbl.setFont(Font.font("Google Sans Flex", FontWeight.NORMAL, 11));
        nameLbl.setStyle("-fx-text-fill: #A2D5C6;");

        TextField nameField = new TextField();
        nameField.setPromptText("e.g. PC2");
        nameField.setStyle("-fx-background-color: rgba(0,0,0,0.7); -fx-text-fill: #F6F6F6; "
            + "-fx-border-color: rgba(162,213,198,0.4); -fx-border-radius: 6; -fx-background-radius: 6; "
            + "-fx-font-family: 'Google Sans Flex';");
        nameField.setPrefWidth(100);

        Label typeLbl = new Label("Type:");
        typeLbl.setFont(Font.font("Google Sans Flex", FontWeight.NORMAL, 11));
        typeLbl.setStyle("-fx-text-fill: #A2D5C6;");

        ComboBox<String> typeCombo = new ComboBox<>();
        typeCombo.getItems().addAll("PC", "Client", "Server", "Router", "Database", "Firewall");
        typeCombo.setValue("PC");
        typeCombo.setStyle("-fx-background-color: rgba(0,0,0,0.7); -fx-text-fill: #F6F6F6; "
            + "-fx-border-color: rgba(162,213,198,0.4); -fx-border-radius: 6; -fx-background-radius: 6;");

        row1.getChildren().addAll(nameLbl, nameField, typeLbl, typeCombo);

        HBox row2 = new HBox(8);
        row2.setAlignment(Pos.CENTER_LEFT);
        row2.setPadding(new Insets(4, 8, 4, 8));

        Label connectLbl = new Label("Connect to:");
        connectLbl.setFont(Font.font("Google Sans Flex", FontWeight.NORMAL, 11));
        connectLbl.setStyle("-fx-text-fill: #A2D5C6;");

        TextField connectField = new TextField();
        connectField.setPromptText("e.g. Server,Router");
        connectField.setStyle("-fx-background-color: rgba(0,0,0,0.7); -fx-text-fill: #F6F6F6; "
            + "-fx-border-color: rgba(162,213,198,0.4); -fx-border-radius: 6; -fx-background-radius: 6; "
            + "-fx-font-family: 'Google Sans Flex';");
        connectField.setPrefWidth(160);

        Button addBtn = createStyledButton("\u2795 Add Node", "#A2D5C6", "#7ab5a2");
        addBtn.setPrefWidth(120);
        addBtn.setPrefHeight(30);

        row2.getChildren().addAll(connectLbl, connectField, addBtn);

        Label addStatus = new Label("");
        addStatus.setStyle("-fx-text-fill: #5a8a78; -fx-font-size: 10px; -fx-font-family: 'Google Sans Flex';");
        addStatus.setPadding(new Insets(2, 8, 2, 8));

        addBtn.setOnAction(e -> {
            String name = nameField.getText().trim();
            String type = typeCombo.getValue();
            String connectStr = connectField.getText().trim();

            if (name.isEmpty()) {
                addStatus.setText("Enter a node name.");
                addStatus.setStyle("-fx-text-fill: #ff4444; -fx-font-size: 10px; -fx-font-family: 'Google Sans Flex';");
                return;
            }
            if (environment.getNodeByName(name) != null) {
                addStatus.setText("Node '" + name + "' already exists.");
                addStatus.setStyle("-fx-text-fill: #ff4444; -fx-font-size: 10px; -fx-font-family: 'Google Sans Flex';");
                return;
            }

            List<String> connections = new ArrayList<>();
            if (!connectStr.isEmpty()) {
                for (String s : connectStr.split(",")) {
                    String trimmed = s.trim();
                    if (!trimmed.isEmpty()) connections.add(trimmed);
                }
            }

            Node newNode = environment.addNode(name, type, connections);
            if (newNode != null) {
                // Calculate position - spread dynamically around the topology
                int existingCount = nodePositions.size();
                double cx = 230, cy = 170;
                double angle = (existingCount * 72.0 + 36) * Math.PI / 180.0;
                double rx = 160 + (existingCount / 5) * 30;
                double ry = 130 + (existingCount / 5) * 25;
                double nx = cx + rx * Math.cos(angle);
                double ny = cy + ry * Math.sin(angle);
                nx = Math.max(40, Math.min(420, nx));
                ny = Math.max(40, Math.min(300, ny));
                nodePositions.put(name, new double[]{nx, ny});

                // Redraw: remove all children except agent circle and agent label
                Label agentLbl = (Label) topologyPane.lookup("#agentLabel");
                topologyPane.getChildren().clear();
                drawEdges(topologyPane);
                for (Node n : environment.getNodes()) {
                    drawNode(topologyPane, n);
                }
                topologyPane.getChildren().add(agentCircle);
                if (agentLbl != null) topologyPane.getChildren().add(agentLbl);

                addStatus.setText("Added node '" + name + "' (" + type + ")");
                addStatus.setStyle("-fx-text-fill: #CFFFE2; -fx-font-size: 10px; -fx-font-family: 'Google Sans Flex';");
                nameField.clear();
                connectField.clear();

                logReport("[NODE] Added '" + name + "' (" + type + ") connected to: " + connections);
                // Trigger a single training episode so the agent can explore the new node
                if (trainingManager != null) {
                    logReport("[TRAINING] Triggering single episode due to node addition");
                    trainingManager.runSingleEpisodeAsync();
                }
            }
        });

        panel.getChildren().addAll(row1, row2, addStatus);
        return panel;
    }

    // ────────────────── ERROR/CRASH REPORT PANEL ──────────────────

    private VBox createReportPanel() {
        VBox panel = createStyledPanel("\uD83D\uDCCB DETAILED REPORT LOG");
        panel.setPrefHeight(180);

        reportLog = new TextArea();
        reportLog.setEditable(false);
        reportLog.setWrapText(true);
        reportLog.setPrefHeight(140);
        reportLog.setStyle(
            "-fx-control-inner-background: rgba(0,0,0,0.8);"
            + "-fx-text-fill: #F6F6F6;"
            + "-fx-font-family: 'Google Sans Flex';"
            + "-fx-font-size: 10px;"
            + "-fx-border-color: rgba(162,213,198,0.3); -fx-border-radius: 6;"
            + "-fx-background-radius: 6;"
        );
        reportLog.setText("Waiting for training to start...\n");

        VBox.setVgrow(reportLog, Priority.ALWAYS);
        panel.getChildren().add(reportLog);
        return panel;
    }

    /** Append a timestamped line to the report log. */
    private void logReport(String message) {
        if (reportLog == null) return;
        String timestamp = String.format("[%tT] ", System.currentTimeMillis());
        Platform.runLater(() -> {
            reportLog.appendText(timestamp + message + "\n");
        });
    }

    // ───────────────── Q-TABLE STATISTICS PANEL ─────────────────────

    private VBox createQTableStatsPanel() {
        VBox panel = createStyledPanel("\uD83D\uDDC2 Q-TABLE STATISTICS");
        panel.setPrefHeight(160);

        qSizeLabel = new Label("0");
        qSizeLabel.setStyle("-fx-text-fill: #CFFFE2; -fx-font-family: 'Google Sans Flex'; -fx-font-weight: bold; -fx-font-size: 11;");

        qCoverageLabel = new Label("0 states");
        qCoverageLabel.setStyle("-fx-text-fill: #CFFFE2; -fx-font-family: 'Google Sans Flex'; -fx-font-weight: bold; -fx-font-size: 11;");

        qTopActionLabel = new Label("\u2014");
        qTopActionLabel.setStyle("-fx-text-fill: #CFFFE2; -fx-font-family: 'Google Sans Flex'; -fx-font-weight: bold; -fx-font-size: 11;");

        VBox statsBox = new VBox(6);
        statsBox.setPadding(new Insets(5, 10, 5, 10));
        statsBox.getChildren().addAll(
            createStatusRow("Q-Entries:", qSizeLabel),
            createStatusRow("States Seen:", qCoverageLabel),
            createStatusRow("Top Action:", qTopActionLabel)
        );

        panel.getChildren().add(statsBox);
        return panel;
    }

    /** Update Q-Table statistics display. */
    private void updateQTableStats() {
        if (qTable == null || qSizeLabel == null) return;
        int size = qTable.size();
        qSizeLabel.setText(String.valueOf(size));

        // Count unique states and per-action positive entries
        Set<String> states = new HashSet<>();
        int[] actionCounts = new int[RLAgent.ACTION_COUNT];
        Map<String, Double> table = new HashMap<>(qTable.getTable());
        for (Map.Entry<String, Double> entry : table.entrySet()) {
            String key = entry.getKey();
            int sep = key.lastIndexOf('|');
            if (sep > 0) {
                states.add(key.substring(0, sep));
                try {
                    int action = Integer.parseInt(key.substring(sep + 1));
                    if (action >= 0 && action < actionCounts.length && entry.getValue() > 0) {
                        actionCounts[action]++;
                    }
                } catch (NumberFormatException ignored) {}
            }
        }
        qCoverageLabel.setText(states.size() + " states");

        int topAction = 0;
        for (int i = 1; i < actionCounts.length; i++) {
            if (actionCounts[i] > actionCounts[topAction]) topAction = i;
        }
        if (size > 0) {
            qTopActionLabel.setText(RLAgent.ACTION_NAMES[topAction] + " (" + actionCounts[topAction] + ")");
        } else {
            qTopActionLabel.setText("\u2014");
        }
    }

    /** Apply episode configuration from text fields. */
    private void applyEpisodeConfig() {
        if (trainingManager == null) return;
        try {
            int episodes = Integer.parseInt(episodesField.getText().trim());
            if (episodes > 0 && episodes <= 10000) {
                trainingManager.setTotalEpisodes(episodes);
            }
        } catch (NumberFormatException ignored) {}
        try {
            int maxSteps = Integer.parseInt(maxStepsField.getText().trim());
            if (maxSteps > 0 && maxSteps <= 10000) {
                trainingManager.setMaxStepsPerEpisode(maxSteps);
            }
        } catch (NumberFormatException ignored) {}
    }

    // ───────────────────────── GRAPH PANEL ─────────────────────────

    private VBox createGraphPanel() {
        VBox panel = createStyledPanel("\uD83D\uDCCA TRAINING GRAPHS");
        graphPanel = new GraphPanel(420, 260);
        graphPanel.setTitle("Live Training Progress");
        panel.getChildren().add(graphPanel);
        return panel;
    }

    // ───────────────────── LEARNING TABLE PANEL ────────────────────

    @SuppressWarnings("unchecked")
    private VBox createLearningTablePanel() {
        VBox panel = createStyledPanel("\uD83D\uDCCB LEARNING RESULTS");
        panel.setPrefHeight(250);

        episodeData = FXCollections.observableArrayList();
        learningTable = new TableView<>(episodeData);
        learningTable.setStyle(
            "-fx-background-color: rgba(0, 0, 0, 0.8);"
            + "-fx-border-color: rgba(162,213,198,0.3); -fx-border-radius: 8;"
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
        VBox panel = createStyledPanel("\uD83D\uDD04 TRAINING STATUS");
        panel.setPrefHeight(200);

        statusEpsilon = createStatusLabel("Exploration Rate", "1.000");
        statusEpisode = createStatusLabel("Current Episode", "0 / 100");
        statusAction = createStatusLabel("Agent Action", "\u2014");
        statusReward = createStatusLabel("Reward Received", "\u2014");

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

    // ───────────────────── DYNAMIC CONDITIONS PANEL ──────────────────

    private VBox createDynamicConditionsPanel() {
        VBox panel = createStyledPanel("\uD83D\uDEE1 DYNAMIC CONDITIONS");
        panel.setPrefHeight(140);

        statusFirewall = createStatusLabel("Firewall", "INACTIVE");
        statusFirewall.setStyle("-fx-text-fill: #5a8a78; -fx-font-family: 'Google Sans Flex'; -fx-font-weight: bold; -fx-font-size: 11;");
        statusIDS = createStatusLabel("IDS", "INACTIVE");
        statusIDS.setStyle("-fx-text-fill: #5a8a78; -fx-font-family: 'Google Sans Flex'; -fx-font-weight: bold; -fx-font-size: 11;");
        statusPatched = createStatusLabel("Server Cred", "UNPATCHED");
        statusPatched.setStyle("-fx-text-fill: #5a8a78; -fx-font-family: 'Google Sans Flex'; -fx-font-weight: bold; -fx-font-size: 11;");

        VBox condBox = new VBox(6);
        condBox.setPadding(new Insets(5, 10, 5, 10));
        condBox.getChildren().addAll(
            createStatusRow("Firewall:", statusFirewall),
            createStatusRow("IDS:", statusIDS),
            createStatusRow("Server Cred:", statusPatched)
        );

        panel.getChildren().add(condBox);
        return panel;
    }

    private HBox createStatusRow(String labelText, Label valueLabel) {
        HBox row = new HBox(8);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(4, 0, 4, 0));
        row.setStyle("-fx-background-color: rgba(0, 0, 0, 0.6); -fx-background-radius: 6;");

        Label lbl = new Label(labelText);
        lbl.setFont(Font.font("Google Sans Flex", FontWeight.NORMAL, 11));
        lbl.setStyle("-fx-text-fill: #A2D5C6;");
        lbl.setPrefWidth(130);
        lbl.setPadding(new Insets(0, 0, 0, 8));

        valueLabel.setPrefWidth(130);
        HBox.setHgrow(valueLabel, Priority.ALWAYS);

        row.getChildren().addAll(lbl, valueLabel);
        return row;
    }

    private Label createStatusLabel(String id, String initial) {
        Label lbl = new Label(initial);
        lbl.setFont(Font.font("Google Sans Flex", FontWeight.BOLD, 12));
        lbl.setStyle("-fx-text-fill: #CFFFE2;");
        return lbl;
    }

    // ──────────────────────── BUTTON PANEL ─────────────────────────

    private VBox createButtonPanel() {
        VBox panel = createStyledPanel("\u2699 CONTROLS");

        VBox btnBox = new VBox(10);
        btnBox.setPadding(new Insets(10));
        btnBox.setAlignment(Pos.CENTER);

        btnStart = createStyledButton("\u25B6  Start Training", "#2ecc71", "#27ae60");
        btnPause = createStyledButton("\u23F8  Pause Training", "#f39c12", "#e67e22");
        btnReset = createStyledButton("\u27F2  Reset Simulation", "#e74c3c", "#c0392b");
        btnShowPath = createStyledButton("\uD83D\uDEE4  Show Optimal Path", "#A2D5C6", "#7ab5a2");

        btnPause.setDisable(true);

        btnStart.setOnAction(e -> onStartTraining());
        btnPause.setOnAction(e -> onPauseTraining());
        btnReset.setOnAction(e -> onResetSimulation());
        btnShowPath.setOnAction(e -> onShowOptimalPath());

        btnBox.getChildren().addAll(btnStart, btnPause, btnReset, btnShowPath);
        panel.getChildren().add(btnBox);

        // Q-Table size label
        Label qInfo = new Label("Q-Table Entries: 0");
        qInfo.setStyle("-fx-text-fill: #5a8a78; -fx-font-size: 10px; -fx-font-family: 'Google Sans Flex';");
        qInfo.setId("qInfoLabel");
        qInfo.setPadding(new Insets(5, 0, 0, 10));
        panel.getChildren().add(qInfo);

        // ── Speed Control ──
        Separator speedSep = new Separator();
        speedSep.setStyle("-fx-background-color: rgba(162,213,198,0.3);");

        Label speedTitle = new Label("\u26A1 TRAINING SPEED");
        speedTitle.setFont(Font.font("Google Sans Flex", FontWeight.BOLD, 11));
        speedTitle.setStyle("-fx-text-fill: #A2D5C6;");
        speedTitle.setPadding(new Insets(4, 0, 0, 0));

        speedSlider = new Slider(1, 200, 30);
        speedSlider.setShowTickLabels(false);
        speedSlider.setPrefWidth(220);
        speedSlider.setStyle("-fx-control-inner-background: rgba(0,0,0,0.6);");

        speedLabel = new Label("Step Delay: 30ms (Normal)");
        speedLabel.setStyle("-fx-text-fill: #5a8a78; -fx-font-size: 10px; -fx-font-family: 'Google Sans Flex';");

        speedSlider.valueProperty().addListener((obs, oldV, newV) -> {
            int delay = newV.intValue();
            String speedDesc = delay <= 5 ? "Blazing" : delay <= 15 ? "Fast" : delay <= 50 ? "Normal" : delay <= 100 ? "Slow" : "Very Slow";
            speedLabel.setText("Step Delay: " + delay + "ms (" + speedDesc + ")");
            if (trainingManager != null) trainingManager.setStepDelay(delay);
        });

        // ── Episode Configuration ──
        Separator configSep = new Separator();
        configSep.setStyle("-fx-background-color: rgba(162,213,198,0.3);");

        Label configTitle = new Label("\u2699 EPISODE CONFIG");
        configTitle.setFont(Font.font("Google Sans Flex", FontWeight.BOLD, 11));
        configTitle.setStyle("-fx-text-fill: #A2D5C6;");
        configTitle.setPadding(new Insets(4, 0, 0, 0));

        HBox epRow = new HBox(6);
        epRow.setAlignment(Pos.CENTER_LEFT);
        epRow.setPadding(new Insets(2, 0, 2, 0));

        Label epLbl = new Label("Episodes:");
        epLbl.setFont(Font.font("Google Sans Flex", FontWeight.NORMAL, 11));
        epLbl.setStyle("-fx-text-fill: #A2D5C6;");

        episodesField = new TextField("100");
        episodesField.setPrefWidth(55);
        episodesField.setStyle("-fx-background-color: rgba(0,0,0,0.7); -fx-text-fill: #F6F6F6; "
            + "-fx-border-color: rgba(162,213,198,0.4); -fx-border-radius: 4; -fx-background-radius: 4; "
            + "-fx-font-family: 'Google Sans Flex'; -fx-font-size: 11;");

        Label stepsLbl = new Label("Max Steps:");
        stepsLbl.setFont(Font.font("Google Sans Flex", FontWeight.NORMAL, 11));
        stepsLbl.setStyle("-fx-text-fill: #A2D5C6;");

        maxStepsField = new TextField("200");
        maxStepsField.setPrefWidth(55);
        maxStepsField.setStyle("-fx-background-color: rgba(0,0,0,0.7); -fx-text-fill: #F6F6F6; "
            + "-fx-border-color: rgba(162,213,198,0.4); -fx-border-radius: 4; -fx-background-radius: 4; "
            + "-fx-font-family: 'Google Sans Flex'; -fx-font-size: 11;");

        epRow.getChildren().addAll(epLbl, episodesField, stepsLbl, maxStepsField);

        episodesField.focusedProperty().addListener((obs, o, n) -> { if (!n) applyEpisodeConfig(); });
        maxStepsField.focusedProperty().addListener((obs, o, n) -> { if (!n) applyEpisodeConfig(); });

        panel.getChildren().addAll(speedSep, speedTitle, speedSlider, speedLabel,
                                   configSep, configTitle, epRow);

        return panel;
    }

    private Button createStyledButton(String text, String color, String hoverColor) {
        Button btn = new Button(text);
        btn.setPrefWidth(220);
        btn.setPrefHeight(38);
        btn.setFont(Font.font("Google Sans Flex", FontWeight.BOLD, 13));
        btn.setStyle(
            "-fx-background-color: " + color + ";"
            + "-fx-text-fill: #000000;"
            + "-fx-background-radius: 8;"
            + "-fx-cursor: hand;"
            + "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.3), 6, 0, 0, 2);"
        );
        btn.setOnMouseEntered(e -> btn.setStyle(
            "-fx-background-color: " + hoverColor + ";"
            + "-fx-text-fill: #000000;"
            + "-fx-background-radius: 8;"
            + "-fx-cursor: hand;"
            + "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.5), 10, 0, 0, 3);"
        ));
        btn.setOnMouseExited(e -> btn.setStyle(
            "-fx-background-color: " + color + ";"
            + "-fx-text-fill: #000000;"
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
            "-fx-background-color: rgba(0, 0, 0, 0.85);"
            + "-fx-background-radius: 12;"
            + "-fx-border-color: rgba(162, 213, 198, 0.3);"
            + "-fx-border-radius: 12;"
            + "-fx-border-width: 1;"
            + "-fx-effect: dropshadow(gaussian, rgba(162, 213, 198, 0.12), 15, 0, 0, 4);"
        );

        Label header = new Label(title);
        header.setFont(Font.font("Google Sans Flex", FontWeight.BOLD, 13));
        header.setStyle("-fx-text-fill: #CFFFE2;");
        header.setPadding(new Insets(0, 0, 4, 0));

        Separator sep = new Separator();
        sep.setStyle("-fx-background-color: rgba(162,213,198,0.3);");

        panel.getChildren().addAll(header, sep);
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

                // Log every action to report
                String rewardStr = String.format("%.1f", update.reward);
                String logLine = "E" + update.episode + " S" + update.step + " | "
                    + update.actionDescription + " → " + update.agentNode.getName()
                    + " | R:" + rewardStr;

                // Detect and report notable events
                String desc = update.actionDescription.toLowerCase();
                if (desc.contains("honeypot")) {
                    logLine += " | ⚠ HONEYPOT TRAP";
                }
                if (desc.contains("firewall") && desc.contains("block")) {
                    logLine += " | 🛡 FIREWALL BLOCKED";
                }
                if (update.idsTriggered && desc.contains("scan")) {
                    logLine += " | 🚨 IDS TRIGGERED";
                }
                if (desc.contains("fail") || desc.contains("invalid")) {
                    logLine += " | ✗ ERROR/FAIL";
                }
                if (update.reward < -10) {
                    logLine += " | ⛔ SEVERE PENALTY";
                }
                if (update.done) {
                    logLine += " | ✓ NODE COMPROMISED";
                }
                logReport(logLine);

                // Update status
                statusEpsilon.setText(String.format("%.4f", update.epsilon));
                statusEpisode.setText(update.episode + " / " + trainingManager.getTotalEpisodes());
                statusAction.setText(truncate(update.actionDescription, 28));
                statusReward.setText(String.format("%.1f", update.reward));

                // Color reward
                if (update.reward > 0) {
                    statusReward.setStyle("-fx-text-fill: #CFFFE2; -fx-font-family: 'Google Sans Flex'; -fx-font-weight: bold; -fx-font-size: 12;");
                } else if (update.reward < 0) {
                    statusReward.setStyle("-fx-text-fill: #ff4444; -fx-font-family: 'Google Sans Flex'; -fx-font-weight: bold; -fx-font-size: 12;");
                } else {
                    statusReward.setStyle("-fx-text-fill: #A2D5C6; -fx-font-family: 'Google Sans Flex'; -fx-font-weight: bold; -fx-font-size: 12;");
                }

                // Update dynamic condition indicators
                if (update.firewallActive) {
                    statusFirewall.setText("ACTIVE");
                    statusFirewall.setStyle("-fx-text-fill: #ff6b6b; -fx-font-family: 'Google Sans Flex'; -fx-font-weight: bold; -fx-font-size: 11;");
                } else {
                    statusFirewall.setText("INACTIVE");
                    statusFirewall.setStyle("-fx-text-fill: #5a8a78; -fx-font-family: 'Google Sans Flex'; -fx-font-weight: bold; -fx-font-size: 11;");
                }
                if (update.idsTriggered) {
                    statusIDS.setText("TRIGGERED");
                    statusIDS.setStyle("-fx-text-fill: #ff6b6b; -fx-font-family: 'Google Sans Flex'; -fx-font-weight: bold; -fx-font-size: 11;");
                } else {
                    statusIDS.setText("INACTIVE");
                    statusIDS.setStyle("-fx-text-fill: #5a8a78; -fx-font-family: 'Google Sans Flex'; -fx-font-weight: bold; -fx-font-size: 11;");
                }
                if (update.serverPatched) {
                    statusPatched.setText("PATCHED");
                    statusPatched.setStyle("-fx-text-fill: #ff6b6b; -fx-font-family: 'Google Sans Flex'; -fx-font-weight: bold; -fx-font-size: 11;");
                } else {
                    statusPatched.setText("UNPATCHED");
                    statusPatched.setStyle("-fx-text-fill: #5a8a78; -fx-font-family: 'Google Sans Flex'; -fx-font-weight: bold; -fx-font-size: 11;");
                }
            });
        });

        trainingManager.setOnEpisodeComplete(result -> {
            Platform.runLater(() -> {
                episodeData.add(new EpisodeRow(
                    String.valueOf(result.episode),
                    String.valueOf(result.steps),
                    String.format("%.1f", result.totalReward),
                    result.success ? "\u2713 YES" : "\u2717 NO"
                ));
                learningTable.scrollTo(episodeData.size() - 1);
                graphPanel.addDataPoint(result.totalReward, result.steps);
                updateQTableStats();

                // Log episode summary
                String status = result.success ? "SUCCESS" : "TIMEOUT";
                logReport("──── Episode " + result.episode + " " + status
                    + " | Steps: " + result.steps
                    + " | Reward: " + String.format("%.1f", result.totalReward) + " ────");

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
                btnStart.setText("\u25B6  Start Training");
                btnPause.setDisable(true);
                showBestPath();
                updateQTableStats();
                logReport("═══════════════ TRAINING COMPLETE ═══════════════");
                logReport("Q-Table entries: " + qTable.size());
                logReport("Best path: " + String.join(" → ", trainingManager.getBestPath()));
                logReport("Best reward: " + String.format("%.1f", trainingManager.getBestReward()));
            });
        });
    }

    private void onStartTraining() {
        if (trainingManager.isPaused()) {
            trainingManager.resumeTraining();
            btnStart.setDisable(true);
            btnPause.setDisable(false);
            logReport("[TRAINING] Resumed");
            return;
        }
        btnStart.setDisable(true);
        btnPause.setDisable(false);
        applyEpisodeConfig();
        logReport("[TRAINING] Started — " + trainingManager.getTotalEpisodes() + " episodes, " + trainingManager.getMaxStepsPerEpisode() + " max steps");
        trainingManager.startTraining();
    }

    private void onPauseTraining() {
        trainingManager.pauseTraining();
        btnPause.setDisable(true);
        btnStart.setDisable(false);
        btnStart.setText("\u25B6  Resume Training");
    }

    private void onResetSimulation() {
        trainingManager.resetTraining();
        episodeData.clear();
        graphPanel.clearData();
        if (reportLog != null) reportLog.setText("Simulation reset. Waiting for training...\n");
        lastAgentNodeName = "PC1";
        attackPathArea.setText("Train the AI to discover the optimal attack path...");
        attackPathArea.setStyle(
            "-fx-control-inner-background: rgba(0,0,0,0.8);"
            + "-fx-text-fill: #A2D5C6;"
            + "-fx-font-family: 'Google Sans Flex';"
            + "-fx-font-size: 12px;"
            + "-fx-border-color: rgba(162,213,198,0.3); -fx-border-radius: 6;"
            + "-fx-background-radius: 6;"
        );
        statusEpsilon.setText("1.000");
        statusEpisode.setText("0 / " + trainingManager.getTotalEpisodes());
        statusAction.setText("\u2014");
        statusReward.setText("\u2014");
        statusReward.setStyle("-fx-text-fill: #CFFFE2; -fx-font-family: 'Google Sans Flex'; -fx-font-weight: bold; -fx-font-size: 12;");

        // Reset dynamic condition labels
        statusFirewall.setText("INACTIVE");
        statusFirewall.setStyle("-fx-text-fill: #5a8a78; -fx-font-family: 'Google Sans Flex'; -fx-font-weight: bold; -fx-font-size: 11;");
        statusIDS.setText("INACTIVE");
        statusIDS.setStyle("-fx-text-fill: #5a8a78; -fx-font-family: 'Google Sans Flex'; -fx-font-weight: bold; -fx-font-size: 11;");
        statusPatched.setText("UNPATCHED");
        statusPatched.setStyle("-fx-text-fill: #5a8a78; -fx-font-family: 'Google Sans Flex'; -fx-font-weight: bold; -fx-font-size: 11;");

        // Reset Q-Table statistics
        if (qSizeLabel != null) qSizeLabel.setText("0");
        if (qCoverageLabel != null) qCoverageLabel.setText("0 states");
        if (qTopActionLabel != null) qTopActionLabel.setText("\u2014");

        btnStart.setDisable(false);
        btnStart.setText("\u25B6  Start Training");
        btnPause.setDisable(true);

        // Reset node visuals
        for (Map.Entry<String, Circle> entry : nodeCircles.entrySet()) {
            entry.getValue().setStroke(Color.web("#A2D5C6", 0.7));
            entry.getValue().setStrokeWidth(2);
        }
        for (Map.Entry<String, DropShadow> entry : nodeGlows.entrySet()) {
            entry.getValue().setColor(Color.web("#A2D5C6"));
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
            attackPathArea.setText("No optimal path discovered yet. Run training first.");
            attackPathArea.setStyle(
                "-fx-control-inner-background: rgba(0,0,0,0.8);"
                + "-fx-text-fill: #A2D5C6;"
                + "-fx-font-family: 'Google Sans Flex';"
                + "-fx-font-size: 12px;"
                + "-fx-border-color: rgba(162,213,198,0.3); -fx-border-radius: 6;"
                + "-fx-background-radius: 6;"
            );
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < path.size(); i++) {
            sb.append(path.get(i));
            if (i < path.size() - 1) sb.append("  \u2192  ");
        }
        attackPathArea.setText(sb.toString());
        attackPathArea.positionCaret(0);
        attackPathArea.setStyle(
            "-fx-control-inner-background: rgba(0,0,0,0.8);"
            + "-fx-text-fill: #CFFFE2;"
            + "-fx-font-family: 'Google Sans Flex';"
            + "-fx-font-size: 12px;"
            + "-fx-font-weight: bold;"
            + "-fx-border-color: rgba(162,213,198,0.3); -fx-border-radius: 6;"
            + "-fx-background-radius: 6;"
        );
    }

    /**
     * Animate agent movement along a straight-line path from lastNode to targetNode.
     * Stops any previous animation before starting the new one.
     */
    private void moveAgentTo(String nodeName, boolean compromised) {
        double[] targetPos = nodePositions.get(nodeName);
        if (targetPos == null) return;

        // Stop any running animation to prevent overlap
        if (currentAgentAnimation != null) {
            currentAgentAnimation.stop();
        }
        if (currentLabelAnimation != null) {
            currentLabelAnimation.stop();
        }

        // Snap agent to start position (current node)
        double[] fromPos = nodePositions.get(lastAgentNodeName);
        if (fromPos != null) {
            agentCircle.setCenterX(fromPos[0]);
            agentCircle.setCenterY(fromPos[1] - 35);
        }

        double targetX = targetPos[0];
        double targetY = targetPos[1] - 35;

        // Animate along the straight-line edge from current node to target node
        currentAgentAnimation = new Timeline(
            new KeyFrame(Duration.millis(250),
                new KeyValue(agentCircle.centerXProperty(), targetX, Interpolator.LINEAR),
                new KeyValue(agentCircle.centerYProperty(), targetY, Interpolator.LINEAR)
            )
        );
        currentAgentAnimation.play();

        Label agentLabel = (Label) topologyPane.lookup("#agentLabel");
        if (agentLabel != null) {
            if (fromPos != null) {
                agentLabel.setLayoutX(fromPos[0] - 22);
                agentLabel.setLayoutY(fromPos[1] - 55);
            }
            currentLabelAnimation = new Timeline(
                new KeyFrame(Duration.millis(250),
                    new KeyValue(agentLabel.layoutXProperty(), targetX - 22, Interpolator.LINEAR),
                    new KeyValue(agentLabel.layoutYProperty(), targetY - 20, Interpolator.LINEAR)
                )
            );
            currentLabelAnimation.play();
        }

        // Track position for next move
        lastAgentNodeName = nodeName;

        if (compromised) {
            glowNode(nodeName, Color.web("#CFFFE2"), 0.7);
        }
    }

    private void glowNode(String nodeName, Color color, double spread) {
        Circle circle = nodeCircles.get(nodeName);
        DropShadow glow = nodeGlows.get(nodeName);
        if (circle != null && glow != null) {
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
        return s.length() > max ? s.substring(0, max) + "\u2026" : s;
    }

    // ─────────────────── OLLAMA AI PANEL ──────────────────────────

    private VBox createAIPanel() {
        VBox panel = createStyledPanel("\uD83E\uDD16 OLLAMA AI (qwen2.5)");
        panel.setPrefHeight(350);

        // Connection status
        ollamaStatus = new Label("\u23F3 Checking Ollama...");
        ollamaStatus.setStyle("-fx-text-fill: #f39c12; -fx-font-size: 10px; -fx-font-family: 'Google Sans Flex';");
        ollamaStatus.setPadding(new Insets(0, 0, 4, 4));

        // ─── Tab-like toggle between Analysis and Chat ───
        HBox tabBar = new HBox(6);
        tabBar.setAlignment(Pos.CENTER_LEFT);
        tabBar.setPadding(new Insets(2, 0, 4, 0));

        Button tabAnalysis = new Button("\uD83D\uDD0D Analysis");
        Button tabChat = new Button("\uD83D\uDCAC Chat");
        tabAnalysis.setStyle("-fx-background-color: #A2D5C6; -fx-text-fill: #000; -fx-background-radius: 6; -fx-font-size: 11; -fx-cursor: hand;");
        tabChat.setStyle("-fx-background-color: rgba(162,213,198,0.2); -fx-text-fill: #A2D5C6; -fx-background-radius: 6; -fx-font-size: 11; -fx-cursor: hand;");

        // Analysis content
        VBox analysisPane = new VBox(6);

        aiAnalysisOutput = new TextArea();
        aiAnalysisOutput.setEditable(false);
        aiAnalysisOutput.setWrapText(true);
        aiAnalysisOutput.setPrefHeight(200);
        aiAnalysisOutput.setStyle(
            "-fx-control-inner-background: rgba(0,0,0,0.85);"
            + "-fx-text-fill: #F6F6F6;"
            + "-fx-font-family: 'Google Sans Flex';"
            + "-fx-font-size: 11px;"
            + "-fx-border-color: rgba(162,213,198,0.3); -fx-border-radius: 6;"
            + "-fx-background-radius: 6;"
        );
        aiAnalysisOutput.setText("Click 'Analyze' to send simulation data to your local Ollama qwen2.5 model.\n");

        btnAnalyze = createStyledButton("\uD83D\uDD0D  Analyze Simulation", "#A2D5C6", "#7ab5a2");
        btnAnalyze.setPrefWidth(260);
        btnAnalyze.setPrefHeight(32);
        btnAnalyze.setOnAction(e -> onAnalyze());

        analysisPane.getChildren().addAll(aiAnalysisOutput, btnAnalyze);

        // Chat content
        VBox chatPane = new VBox(6);
        chatPane.setVisible(false);
        chatPane.setManaged(false);

        aiChatOutput = new TextArea();
        aiChatOutput.setEditable(false);
        aiChatOutput.setWrapText(true);
        aiChatOutput.setPrefHeight(180);
        aiChatOutput.setStyle(
            "-fx-control-inner-background: rgba(0,0,0,0.85);"
            + "-fx-text-fill: #F6F6F6;"
            + "-fx-font-family: 'Google Sans Flex';"
            + "-fx-font-size: 11px;"
            + "-fx-border-color: rgba(162,213,198,0.3); -fx-border-radius: 6;"
            + "-fx-background-radius: 6;"
        );
        aiChatOutput.setText("Ask anything about the simulation, attack strategies, or cybersecurity...\n\n");

        HBox chatInputRow = new HBox(6);
        chatInputRow.setAlignment(Pos.CENTER_LEFT);

        aiChatInput = new TextField();
        aiChatInput.setPromptText("Ask the AI...");
        aiChatInput.setStyle(
            "-fx-background-color: rgba(0,0,0,0.7); -fx-text-fill: #F6F6F6;"
            + "-fx-border-color: rgba(162,213,198,0.4); -fx-border-radius: 6; -fx-background-radius: 6;"
            + "-fx-font-family: 'Google Sans Flex'; -fx-font-size: 11;"
        );
        HBox.setHgrow(aiChatInput, Priority.ALWAYS);

        btnChatSend = createStyledButton("\u27A4", "#A2D5C6", "#7ab5a2");
        btnChatSend.setPrefWidth(40);
        btnChatSend.setPrefHeight(30);
        btnChatSend.setOnAction(e -> onChatSend());
        aiChatInput.setOnAction(e -> onChatSend());

        chatInputRow.getChildren().addAll(aiChatInput, btnChatSend);
        chatPane.getChildren().addAll(aiChatOutput, chatInputRow);

        // Tab switching logic
        tabAnalysis.setOnAction(e -> {
            analysisPane.setVisible(true);
            analysisPane.setManaged(true);
            chatPane.setVisible(false);
            chatPane.setManaged(false);
            tabAnalysis.setStyle("-fx-background-color: #A2D5C6; -fx-text-fill: #000; -fx-background-radius: 6; -fx-font-size: 11; -fx-cursor: hand;");
            tabChat.setStyle("-fx-background-color: rgba(162,213,198,0.2); -fx-text-fill: #A2D5C6; -fx-background-radius: 6; -fx-font-size: 11; -fx-cursor: hand;");
        });
        tabChat.setOnAction(e -> {
            analysisPane.setVisible(false);
            analysisPane.setManaged(false);
            chatPane.setVisible(true);
            chatPane.setManaged(true);
            tabChat.setStyle("-fx-background-color: #A2D5C6; -fx-text-fill: #000; -fx-background-radius: 6; -fx-font-size: 11; -fx-cursor: hand;");
            tabAnalysis.setStyle("-fx-background-color: rgba(162,213,198,0.2); -fx-text-fill: #A2D5C6; -fx-background-radius: 6; -fx-font-size: 11; -fx-cursor: hand;");
        });

        tabBar.getChildren().addAll(tabAnalysis, tabChat);
        panel.getChildren().addAll(ollamaStatus, tabBar, analysisPane, chatPane);
        return panel;
    }

    private void checkOllamaConnection() {
        OllamaClient.isAvailable().thenAccept(available -> {
            Platform.runLater(() -> {
                if (available) {
                    ollamaStatus.setText("\u2705 Ollama connected — qwen2.5 ready");
                    ollamaStatus.setStyle("-fx-text-fill: #CFFFE2; -fx-font-size: 10px; -fx-font-family: 'Google Sans Flex';");
                } else {
                    ollamaStatus.setText("\u274C Ollama not running — start with: ollama serve");
                    ollamaStatus.setStyle("-fx-text-fill: #ff6b6b; -fx-font-size: 10px; -fx-font-family: 'Google Sans Flex';");
                }
            });
        });
    }

    private void onAnalyze() {
        btnAnalyze.setDisable(true);
        aiAnalysisOutput.setText("\u23F3 Sending simulation data to qwen2.5...\n\n");

        String prompt = OllamaClient.buildAnalysisPrompt(
            environment,
            trainingManager.getResults(),
            trainingManager.getBestPath(),
            trainingManager.getBestReward(),
            qTable.size()
        );

        OllamaClient.generateStreaming(prompt,
            token -> Platform.runLater(() -> aiAnalysisOutput.appendText(token)),
            () -> Platform.runLater(() -> {
                btnAnalyze.setDisable(false);
                aiAnalysisOutput.appendText("\n\n--- Analysis complete ---");
                logReport("[AI] Ollama analysis completed");
            })
        );
    }

    private void onChatSend() {
        String userMsg = aiChatInput.getText().trim();
        if (userMsg.isEmpty()) return;

        aiChatInput.clear();
        btnChatSend.setDisable(true);
        aiChatOutput.appendText("\n\uD83D\uDC64 You: " + userMsg + "\n\n\uD83E\uDD16 AI: ");

        // Build context-aware prompt
        StringBuilder prompt = new StringBuilder();
        prompt.append("You are an AI cybersecurity assistant embedded in NetTest, ");
        prompt.append("a Q-Learning network attack simulation tool.\n\n");

        // Add current state context
        prompt.append("Current simulation state:\n");
        prompt.append("- Network nodes: ");
        for (Node n : environment.getNodes()) {
            prompt.append(n.getName()).append(" ");
        }
        prompt.append("\n");
        prompt.append("- Firewall: ").append(environment.isFirewallActive() ? "ACTIVE" : "INACTIVE").append("\n");
        prompt.append("- IDS: ").append(environment.isIdsTriggered() ? "TRIGGERED" : "INACTIVE").append("\n");
        prompt.append("- Episodes completed: ").append(trainingManager.getResults().size()).append("\n");
        if (!trainingManager.getBestPath().isEmpty()) {
            prompt.append("- Best attack path: ").append(String.join(" → ", trainingManager.getBestPath())).append("\n");
        }
        prompt.append("\nUser question: ").append(userMsg).append("\n\n");
        prompt.append("Answer concisely (max 150 words). Be helpful and technical.");

        OllamaClient.generateStreaming(prompt.toString(),
            token -> Platform.runLater(() -> aiChatOutput.appendText(token)),
            () -> Platform.runLater(() -> {
                btnChatSend.setDisable(false);
                aiChatOutput.appendText("\n");
            })
        );
    }

    // ───────────────── TRANSPARENT SCROLL PANE ─────────────────────

    private ScrollPane createTransparentScrollPane(javafx.scene.Node content) {
        ScrollPane sp = new ScrollPane(content);
        sp.setFitToWidth(true);
        sp.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        sp.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        sp.getStyleClass().add("transparent-scroll");
        sp.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        return sp;
    }

    // ────────────────────────── GLOBAL CSS ─────────────────────────

    private String getGlobalCSS() {
        return String.join("",
            ".transparent-scroll { -fx-background: transparent; -fx-background-color: transparent; }",
            ".transparent-scroll > .viewport { -fx-background: transparent; -fx-background-color: transparent; }",
            ".transparent-scroll .scroll-bar:vertical { -fx-background-color: rgba(0,0,0,0.3); -fx-pref-width: 8; }",
            ".transparent-scroll .scroll-bar:vertical .thumb { -fx-background-color: rgba(162,213,198,0.4); -fx-background-radius: 4; }",
            ".transparent-scroll .scroll-bar:vertical .increment-button, .transparent-scroll .scroll-bar:vertical .decrement-button { -fx-background-color: transparent; -fx-padding: 0; }",
            ".transparent-scroll .scroll-bar:vertical .increment-arrow, .transparent-scroll .scroll-bar:vertical .decrement-arrow { -fx-background-color: transparent; -fx-shape: \"\"; -fx-padding: 0; }",
            ".table-view { -fx-background-color: rgba(0,0,0,0.8); -fx-border-color: rgba(162,213,198,0.3); }",
            ".table-view .column-header-background { -fx-background-color: rgba(10,20,15,0.9); }",
            ".table-view .column-header .label { -fx-text-fill: %23CFFFE2; -fx-font-family: 'Google Sans Flex'; -fx-font-size: 11px; }",
            ".table-view .table-row-cell { -fx-background-color: rgba(0,0,0,0.7); -fx-border-color: rgba(162,213,198,0.1); }",
            ".table-view .table-row-cell:selected { -fx-background-color: rgba(162,213,198,0.2); }",
            ".table-view .table-cell { -fx-text-fill: %23F6F6F6; -fx-font-family: 'Google Sans Flex'; -fx-font-size: 11px; }",
            ".table-view .placeholder .label { -fx-text-fill: %235a8a78; }",
            ".scroll-bar { -fx-background-color: rgba(0,0,0,0.5); }",
            ".scroll-bar .thumb { -fx-background-color: rgba(162,213,198,0.35); -fx-background-radius: 4; }",
            ".scroll-bar .increment-button, .scroll-bar .decrement-button { -fx-background-color: transparent; }",
            ".scroll-bar .increment-arrow, .scroll-bar .decrement-arrow { -fx-background-color: transparent; -fx-shape: \"\"; -fx-padding: 0; }",
            ".separator .line { -fx-border-color: rgba(162,213,198,0.3); }"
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
