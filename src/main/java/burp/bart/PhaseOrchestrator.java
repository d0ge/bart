package burp.bart;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class PhaseOrchestrator {

    private static final ObjectMapper mapper = new ObjectMapper();

    /** Reads tools.json and returns CLI flags for the given phase. */
    static List<String> loadPhaseFlags(Path bartDir, String phase) {
        Path toolsJson = bartDir.resolve("tools.json");
        if (!Files.exists(toolsJson)) return List.of();
        try {
            JsonNode root = mapper.readTree(toolsJson.toFile());
            JsonNode phaseNode = root.path(phase.toLowerCase());
            if (!phaseNode.isObject()) return List.of();
            List<String> flags = new ArrayList<>();
            phaseNode.fields().forEachRemaining(entry -> {
                String value = entry.getValue().asText("").strip();
                if (!value.isEmpty()) {
                    flags.add(entry.getKey());
                    flags.add(value);
                }
            });
            return flags;
        } catch (Exception e) {
            return List.of();
        }
    }

    public static PhaseResult runPhase(String template, Map<String, String> replacements,
                                        ProgressLogger logger, String phase, String label,
                                        Path bartDir) {
        String prompt = template;
        for (Map.Entry<String, String> e : replacements.entrySet()) {
            prompt = prompt.replace(e.getKey(), e.getValue());
        }

        ClaudeResult result = ClaudeInvoker.invoke(prompt, logger, phase,
                loadPhaseFlags(bartDir, phase), bartDir);

        if (result.error != null && !result.error.isEmpty()) {
            return new PhaseResult(false, result.output, label + " error: " + result.error);
        }
        if (ClaudeInvoker.SIGNAL_TASK_FAILED.equals(result.signal)) {
            return new PhaseResult(false, result.output, label + " reported failure");
        }
        if (ClaudeInvoker.SIGNAL_TASK_DONE.equals(result.signal)) {
            return new PhaseResult(true, result.output, "");
        }
        return new PhaseResult(false, result.output, label + " did not signal completion");
    }

    public static String compactFailure(String phase, String reason, String output,
                                         String compactTemplate, ProgressLogger logger,
                                         Path bartDir) {
        logger.compact("Summarizing " + phase + " failure...");
        String prompt = compactTemplate
                .replace("{{PHASE}}", phase)
                .replace("{{REASON}}", reason)
                .replace("{{OUTPUT}}", output);

        ClaudeResult result = ClaudeInvoker.invoke(prompt, logger, "COMPACT",
                loadPhaseFlags(bartDir, "compact"), bartDir);
        if (result.error != null || result.output.isBlank()) {
            return reason;
        }
        return result.output.strip();
    }
}
