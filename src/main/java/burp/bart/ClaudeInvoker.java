package burp.bart;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

public class ClaudeInvoker {
    public static final String SIGNAL_TASK_DONE   = "<<<BART:TASK_DONE>>>";
    public static final String SIGNAL_TASK_FAILED = "<<<BART:TASK_FAILED>>>";

    private static final ObjectMapper mapper = new ObjectMapper();

    private static String extractText(JsonNode event) {
        String type = event.path("type").asText("");
        switch (type) {
            case "assistant": {
                JsonNode content = event.path("message").path("content");
                StringBuilder sb = new StringBuilder();
                if (content.isArray()) {
                    for (JsonNode block : content) {
                        if ("text".equals(block.path("type").asText())) {
                            sb.append(block.path("text").asText(""));
                        }
                    }
                }
                return sb.toString();
            }
            case "content_block_delta": {
                JsonNode delta = event.path("delta");
                if ("text_delta".equals(delta.path("type").asText())) {
                    return delta.path("text").asText("");
                }
                return "";
            }
            case "result": {
                JsonNode result = event.path("result");
                if (result.isTextual()) return result.asText("");
                if ("text".equals(result.path("type").asText())) return result.path("text").asText("");
                return "";
            }
            default:
                return "";
        }
    }

    private static String detectSignal(String text) {
        if (text.contains(SIGNAL_TASK_DONE))   return SIGNAL_TASK_DONE;
        if (text.contains(SIGNAL_TASK_FAILED)) return SIGNAL_TASK_FAILED;
        return null;
    }

    public static ClaudeResult invoke(String prompt, ProgressLogger logger, String phase,
                                      List<String> extraFlags, Path workDir) {
        List<String> cmd = new ArrayList<>();
        cmd.add("claude");
        cmd.add("-p");
        cmd.add(prompt);
        cmd.add("--dangerously-skip-permissions");
        cmd.add("--output-format");
        cmd.add("stream-json");
        cmd.add("--verbose");
        cmd.addAll(extraFlags);

        logger.debug("Invoking claude prompt length=" + prompt.length());

        Process process;
        try {
            process = new ProcessBuilder(cmd)
                    .directory(workDir.toFile())
                    .redirectErrorStream(false)
                    .redirectInput(ProcessBuilder.Redirect.from(new java.io.File("/dev/null")))
                    .start();
        } catch (Exception e) {
            return new ClaudeResult("", null, "'claude' command not found: " + e.getMessage());
        }

        // Capture stderr on daemon thread to prevent pipe-buffer deadlock
        StringBuilder stderrBuf = new StringBuilder();
        Thread stderrGobbler = new Thread(() -> {
            try (BufferedReader br = new BufferedReader(new InputStreamReader(process.getErrorStream()))) {
                String l;
                while ((l = br.readLine()) != null) {
                    synchronized (stderrBuf) { stderrBuf.append(l).append('\n'); }
                    logger.debug("[stderr] " + l);
                }
            } catch (Exception ignored) {}
        });
        stderrGobbler.setDaemon(true);
        stderrGobbler.start();

        StringBuilder collected = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.strip();
                if (line.isEmpty()) continue;
                logger.debug("[stream] " + line);
                try {
                    JsonNode event = mapper.readTree(line);
                    String text = extractText(event);
                    if (!text.isEmpty()) {
                        collected.append(text);
                        logger.stream(phase, text);
                    }
                } catch (Exception e) {
                    logger.debug("Non-JSON line: " + line.substring(0, Math.min(100, line.length())));
                }
            }
        } catch (Exception e) {
            process.destroyForcibly();
            return new ClaudeResult(collected.toString(), null, "IO error reading claude output: " + e.getMessage());
        }

        boolean finished;
        try {
            finished = process.waitFor(600, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            process.destroyForcibly();
            return new ClaudeResult(collected.toString(), null, "Interrupted waiting for claude");
        }

        if (!finished) {
            process.destroyForcibly();
            return new ClaudeResult(collected.toString(), null, "Claude timed out after 600s");
        }

        String output = collected.toString();
        if (process.exitValue() != 0 && output.isEmpty()) {
            String stderr = stderrBuf.toString().strip();
            String detail = stderr.isEmpty() ? "" : ": " + stderr.substring(0, Math.min(500, stderr.length()));
            return new ClaudeResult(output, null, "Claude exited with code " + process.exitValue() + detail);
        }

        String signal = detectSignal(output);
        return new ClaudeResult(output, signal, null);
    }
}
