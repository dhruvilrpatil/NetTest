package com.nettest;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

import java.util.ArrayList;
import java.util.List;

/**
 * Custom graph panel that draws live Episode vs Reward and Episode vs Steps charts.
 */
public class GraphPanel extends Pane {

    private final Canvas canvas;
    private final List<Double> rewardData = new ArrayList<>();
    private final List<Integer> stepsData = new ArrayList<>();
    private String title = "Training Progress";

    public GraphPanel(double width, double height) {
        this.canvas = new Canvas(width, height);
        getChildren().add(canvas);
        setPrefSize(width, height);
        draw();
    }

    public void addDataPoint(double reward, int steps) {
        rewardData.add(reward);
        stepsData.add(steps);
        draw();
    }

    public void clearData() {
        rewardData.clear();
        stepsData.clear();
        draw();
    }

    private void draw() {
        GraphicsContext gc = canvas.getGraphicsContext2D();
        double w = canvas.getWidth();
        double h = canvas.getHeight();

        // Background
        gc.setFill(Color.rgb(20, 15, 35, 0.9));
        gc.fillRoundRect(0, 0, w, h, 15, 15);

        // Border glow
        gc.setStroke(Color.rgb(138, 43, 226, 0.6));
        gc.setLineWidth(2);
        gc.strokeRoundRect(1, 1, w - 2, h - 2, 15, 15);

        // Title
        gc.setFill(Color.rgb(200, 170, 255));
        gc.setFont(Font.font("Consolas", FontWeight.BOLD, 14));
        gc.fillText(title, 15, 25);

        double margin = 45;
        double graphW = w - margin * 2;
        double graphH = (h - 70) / 2 - 10;

        // Draw Reward Graph
        drawGraph(gc, margin, 40, graphW, graphH, rewardData, "Episode vs Reward",
                  Color.rgb(0, 255, 200, 0.9), Color.rgb(0, 255, 200, 0.2));

        // Draw Steps Graph
        double stepsY = 40 + graphH + 25;
        List<Double> stepsAsDouble = new ArrayList<>();
        for (int s : stepsData) stepsAsDouble.add((double) s);
        drawGraph(gc, margin, stepsY, graphW, graphH, stepsAsDouble, "Episode vs Steps",
                  Color.rgb(255, 100, 150, 0.9), Color.rgb(255, 100, 150, 0.2));
    }

    private void drawGraph(GraphicsContext gc, double x, double y, double w, double h,
                           List<Double> data, String label, Color lineColor, Color fillColor) {
        // Graph background
        gc.setFill(Color.rgb(10, 8, 25, 0.7));
        gc.fillRoundRect(x - 5, y, w + 10, h, 8, 8);

        // Label
        gc.setFill(Color.rgb(180, 160, 220));
        gc.setFont(Font.font("Consolas", FontWeight.NORMAL, 11));
        gc.fillText(label, x, y - 3);

        if (data.isEmpty()) {
            gc.setFill(Color.rgb(100, 80, 140));
            gc.setFont(Font.font("Consolas", FontWeight.NORMAL, 12));
            gc.fillText("No data yet...", x + w / 2 - 40, y + h / 2);
            return;
        }

        // Find data bounds
        double minVal = data.stream().mapToDouble(d -> d).min().orElse(0);
        double maxVal = data.stream().mapToDouble(d -> d).max().orElse(1);
        if (maxVal == minVal) { maxVal = minVal + 1; }

        double range = maxVal - minVal;
        int n = data.size();
        double stepX = n > 1 ? w / (n - 1) : w;

        // Grid lines
        gc.setStroke(Color.rgb(60, 50, 80, 0.5));
        gc.setLineWidth(0.5);
        for (int i = 0; i <= 4; i++) {
            double gy = y + h - (h * i / 4.0);
            gc.strokeLine(x, gy, x + w, gy);
            double val = minVal + range * i / 4.0;
            gc.setFill(Color.rgb(120, 100, 160));
            gc.setFont(Font.font("Consolas", 9));
            gc.fillText(String.format("%.0f", val), x - 35, gy + 3);
        }

        // Draw filled area under the line
        gc.setFill(fillColor);
        gc.beginPath();
        gc.moveTo(x, y + h);
        for (int i = 0; i < n; i++) {
            double px = x + (n > 1 ? i * stepX : w / 2);
            double py = y + h - ((data.get(i) - minVal) / range) * h;
            gc.lineTo(px, py);
        }
        gc.lineTo(x + (n > 1 ? (n - 1) * stepX : w / 2), y + h);
        gc.closePath();
        gc.fill();

        // Draw line
        gc.setStroke(lineColor);
        gc.setLineWidth(2);
        gc.beginPath();
        for (int i = 0; i < n; i++) {
            double px = x + (n > 1 ? i * stepX : w / 2);
            double py = y + h - ((data.get(i) - minVal) / range) * h;
            if (i == 0) gc.moveTo(px, py);
            else gc.lineTo(px, py);
        }
        gc.stroke();

        // Draw dots for last few points
        int dotStart = Math.max(0, n - 20);
        gc.setFill(lineColor);
        for (int i = dotStart; i < n; i++) {
            double px = x + (n > 1 ? i * stepX : w / 2);
            double py = y + h - ((data.get(i) - minVal) / range) * h;
            gc.fillOval(px - 2.5, py - 2.5, 5, 5);
        }
    }

    public void setTitle(String title) {
        this.title = title;
        draw();
    }

    public void resize(double width, double height) {
        canvas.setWidth(width);
        canvas.setHeight(height);
        setPrefSize(width, height);
        draw();
    }
}
