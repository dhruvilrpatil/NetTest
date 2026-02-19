package com.nettest;

import javafx.application.Application;
import javafx.stage.Stage;

/**
 * NetTest — AI Agent Driven Network Attack Optimization Simulator
 *
 * Main entry point for the JavaFX application.
 * Launches the cybersecurity simulation dashboard where an RL agent
 * learns optimal network attack paths via Q-Learning.
 */
public class NetTestApp extends Application {

    @Override
    public void start(Stage primaryStage) {
        SimulatorController controller = new SimulatorController(primaryStage);
        controller.buildAndShow();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
