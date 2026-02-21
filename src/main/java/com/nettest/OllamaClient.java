package com.nettest;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public class OllamaClient {

    private static final String BASE_URL = "http://localhost:11434";
    private static final String MODEL = "qwen2.5";


    public static CompletableFuture<String> generateStreaming(String prompt,Consumer<String> onToken,Runnable onComplete) {
        return CompletableFuture.supplyAsync(() -> {
            StringBuilder fullResponse = new StringBuilder();
            try {
                URL url = new URL(BASE_URL + "/api/generate");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(120000);


                String json = "{\"model\":\"" + MODEL + "\","
                    + "\"prompt\":" + escapeJson(prompt) + ","
                    + "\"stream\":true}";

                try (OutputStream os = conn.getOutputStream()) {
                    os.write(json.getBytes(StandardCharsets.UTF_8));
                }

                int status = conn.getResponseCode();
                if (status != 200) {
                    String err = readStream(conn.getErrorStream());
                    String msg = "[Ollama Error " + status + "] " + err;
                    if (onToken != null) onToken.accept(msg);
                    if (onComplete != null) onComplete.run();
                    return msg;
                }

                // Read streaming NDJSON response
                try (BufferedReader br = new BufferedReader(
                        new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        String token = extractField(line, "response");
                        if (token != null && !token.isEmpty()) {
                            fullResponse.append(token);
                            if (onToken != null) onToken.accept(token);
                        }
                        String err = extractField(line, "error");
                        if (err != null && !err.isEmpty()) {
                            if (onToken != null) onToken.accept("[Ollama Error] " + err);
                        }
                        // Check if done
                        if (extractBooleanField(line, "done")) break;
                    }
                }

                if (onComplete != null) onComplete.run();
                return fullResponse.toString();

            } catch (java.net.ConnectException ce) {
                String msg = "[Connection Failed] Ollama is not running. Start it with: ollama serve";
                if (onToken != null) onToken.accept(msg);
                if (onComplete != null) onComplete.run();
                return msg;
            } catch (Exception e) {
                String msg = "[Error] " + e.getClass().getSimpleName() + ": " + e.getMessage();
                if (onToken != null) onToken.accept(msg);
                if (onComplete != null) onComplete.run();
                return msg;
            }
        });
    }

    /**
     * Build an analysis prompt from current simulation state.
     */
    public static String buildAnalysisPrompt(NetworkEnvironment env,
                                              List<TrainingManager.EpisodeResult> results,
                                              List<String> bestPath,
                                              double bestReward,
                                              int qTableSize) {
        StringBuilder sb = new StringBuilder();
        sb.append("You are a cybersecurity AI analyst reviewing a Q-Learning network attack simulation.\n\n");

        // Network topology
        sb.append("## Network Topology\n");
        for (Node n : env.getNodes()) {
            sb.append("- **").append(n.getName()).append("**: ")
              .append("Ports=").append(n.getOpenPorts())
              .append(", Cred=").append(n.getCredentialStatus())
              .append(", Exploitability=").append(n.getExploitabilityScore())
              .append(", Neighbors=");
            for (int i = 0; i < n.getNeighbors().size(); i++) {
                if (i > 0) sb.append(",");
                sb.append(n.getNeighbors().get(i).getName());
            }
            sb.append("\n");
        }

        // Dynamic conditions
        sb.append("\n## Dynamic Conditions\n");
        sb.append("- Firewall: ").append(env.isFirewallActive() ? "ACTIVE" : "INACTIVE").append("\n");
        sb.append("- IDS: ").append(env.isIdsTriggered() ? "TRIGGERED" : "INACTIVE").append("\n");
        sb.append("- Server Credentials: ").append(env.isServerCredentialPatched() ? "PATCHED" : "UNPATCHED").append("\n");
        sb.append("- Server Exploit Count: ").append(env.getServerExploitCount()).append("\n");

        // Training results summary
        sb.append("\n## Training Results\n");
        sb.append("- Total episodes completed: ").append(results.size()).append("\n");
        sb.append("- Q-Table entries: ").append(qTableSize).append("\n");

        if (!results.isEmpty()) {
            long successes = results.stream().filter(r -> r.success).count();
            double avgReward = results.stream().mapToDouble(r -> r.totalReward).average().orElse(0);
            double avgSteps = results.stream().mapToInt(r -> r.steps).average().orElse(0);

            // Last 10 episodes
            int start = Math.max(0, results.size() - 10);
            long recentSuccesses = results.subList(start, results.size()).stream().filter(r -> r.success).count();

            sb.append("- Success rate: ").append(successes).append("/").append(results.size())
              .append(" (").append(String.format("%.1f%%", 100.0 * successes / results.size())).append(")\n");
            sb.append("- Average reward: ").append(String.format("%.1f", avgReward)).append("\n");
            sb.append("- Average steps: ").append(String.format("%.0f", avgSteps)).append("\n");
            sb.append("- Recent 10 episode success rate: ").append(recentSuccesses).append("/10\n");
        }

        if (!bestPath.isEmpty()) {
            sb.append("- Best attack path: ").append(String.join(" → ", bestPath)).append("\n");
            sb.append("- Best reward: ").append(String.format("%.1f", bestReward)).append("\n");
        }

        sb.append("\n## Task\n");
        sb.append("Provide a concise security analysis (~200 words):\n");
        sb.append("1. Evaluate the network's vulnerability posture\n");
        sb.append("2. Assess the AI agent's learned attack strategy\n");
        sb.append("3. Identify the most critical security weaknesses\n");
        sb.append("4. Recommend specific mitigation measures\n");
        sb.append("5. Rate the overall network security (1-10)\n");

        return sb.toString();
    }

    /**
     * Check if Ollama is reachable.
     */
    public static CompletableFuture<Boolean> isAvailable() {
        return CompletableFuture.supplyAsync(() -> {
            try {
                URL url = new URL(BASE_URL + "/api/tags");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(3000);
                conn.setReadTimeout(3000);
                return conn.getResponseCode() == 200;
            } catch (Exception e) {
                return false;
            }
        });
    }

    // ──────────── Helpers ────────────

    private static String escapeJson(String s) {
        StringBuilder sb = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"':  sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        sb.append("\"");
        return sb.toString();
    }

    /** Simple JSON field extractor (no dependency on a JSON library). */
    static String extractField(String json, String field) {
        String key = "\"" + field + "\"";
        int start = json.indexOf(key);
        if (start < 0) return null;

        int colon = json.indexOf(':', start + key.length());
        if (colon < 0) return null;

        int valueStart = colon + 1;
        while (valueStart < json.length() && Character.isWhitespace(json.charAt(valueStart))) {
            valueStart++;
        }
        if (valueStart >= json.length() || json.charAt(valueStart) != '"') {
            return null;
        }
        start = valueStart + 1;

        StringBuilder sb = new StringBuilder();
        for (int i = start; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c == '"') break;
            if (c == '\\' && i + 1 < json.length()) {
                char next = json.charAt(i + 1);
                switch (next) {
                    case 'n': sb.append('\n'); i++; break;
                    case 't': sb.append('\t'); i++; break;
                    case 'r': sb.append('\r'); i++; break;
                    case '"': sb.append('"'); i++; break;
                    case '\\': sb.append('\\'); i++; break;
                    default: sb.append(c); break;
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    /** Extract a boolean JSON field value (e.g., "done": true). */
    static boolean extractBooleanField(String json, String field) {
        String key = "\"" + field + "\"";
        int start = json.indexOf(key);
        if (start < 0) return false;

        int colon = json.indexOf(':', start + key.length());
        if (colon < 0) return false;

        int valueStart = colon + 1;
        while (valueStart < json.length() && Character.isWhitespace(json.charAt(valueStart))) {
            valueStart++;
        }

        return json.regionMatches(true, valueStart, "true", 0, 4);
    }

    private static String readStream(InputStream is) {
        if (is == null) return "";
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            return sb.toString();
        } catch (IOException e) {
            return e.getMessage();
        }
    }
}
