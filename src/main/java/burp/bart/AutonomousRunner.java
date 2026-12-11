package burp.bart;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class AutonomousRunner {
    private final BartConfig config;
    private final ProgressLogger logger;
    private final Path bartDir;
    private final DatabaseManager db;

    private volatile ExecutorService executor;
    private final Object claimLock = new Object();
    private final AtomicInteger processed = new AtomicInteger();
    private final AtomicInteger succeeded = new AtomicInteger();
    private final AtomicInteger failed    = new AtomicInteger();

    public AutonomousRunner(BartConfig config, ProgressLogger logger, Path bartDir,
                             DatabaseManager db) {
        this.config = config;
        this.logger = logger;
        this.bartDir = bartDir;
        this.db = db;
    }

    public boolean run() {
        try {
            // Fail fast with a clear message if .bart is missing
            if (!Files.isDirectory(bartDir)) {
                logger.error("'.bart' directory not found at: " + bartDir);
                logger.error("Run from the project root: java -jar build/libs/bart.jar");
                return false;
            }
            for (String f : new String[]{"prompts/worker.md", "prompts/validator.md", "prompts/compact.md"}) {
                if (!Files.exists(bartDir.resolve(f))) {
                    logger.error("Missing required file: " + bartDir.resolve(f));
                    return false;
                }
            }

            logger.info("Initializing database...");
            db.initSchema();

            // Load templates
            final String workerTemplate   = readTemplate("worker.md");
            final String validatorTemplate = readTemplate("validator.md");
            final String compactTemplate  = readTemplate("compact.md");

            int workerCount = Math.max(1, config.workerCount);
            logger.info("Starting " + workerCount + " worker thread(s)...");
            executor = Executors.newFixedThreadPool(workerCount);

            for (int i = 0; i < workerCount; i++) {
                executor.submit(() -> {
                    while (!Thread.currentThread().isInterrupted()) {
                        Map<String, Object> item;
                        int organizerId;

                        synchronized (claimLock) {
                            try {
                                List<Map<String, Object>> items = McpFetcher.fetchItems(logger);
                                if (items.isEmpty()) {
                                    logger.error("No items fetched from proxy MCP server");
                                    break;
                                }
                                db.syncItems(items);

                                item = db.getNextPending(config.maxAttempts);
                                if (item == null) {
                                    logger.info("No unprocessed items remain. Worker exiting.");
                                    break;
                                }

                                organizerId = (Integer) item.get("organizer_id");
                                db.markProcessing(organizerId);
                                processed.incrementAndGet();
                            } catch (Exception e) {
                                logger.error("Error claiming next item: " + e.getMessage());
                                break;
                            }
                        }
                        String taskText = buildTaskDescription(item);

                        logger.info("Processing item " + organizerId + " - " + item.get("url"));

                        try {
                            boolean[] result = processItemPipeline(
                                    organizerId, taskText,
                                    workerTemplate, validatorTemplate, compactTemplate);

                            boolean completed   = result[0];
                            boolean workerOk    = result[1];
                            boolean validatorOk = result[2];

                            if (completed) {
                                db.markCompleted(organizerId, workerOk, validatorOk);
                                succeeded.incrementAndGet();
                                logger.tasksCompleted.incrementAndGet();
                                logger.info("Item " + organizerId + " completed");
                            } else {
                                db.markFailed(organizerId);
                                failed.incrementAndGet();
                                logger.info("Item " + organizerId + " failed");
                            }
                        } catch (Exception e) {
                            logger.error("Pipeline error for item " + organizerId + ": " + e.getMessage());
                            try {
                                db.markFailed(organizerId);
                            } catch (Exception ignored) {}
                            failed.incrementAndGet();
                        }
                        logger.taskCount.set(processed.get());
                    }
                });
            }

            executor.shutdown();
            executor.awaitTermination(Long.MAX_VALUE, TimeUnit.SECONDS);

            // Summary
            logger.info("=".repeat(60));
            logger.info("Autonomous mode execution summary:");
            logger.info("  Items processed: " + processed.get());
            logger.info("  Items succeeded: " + succeeded.get());
            logger.info("  Items failed:    " + failed.get());
            logger.info("  Database: autonomous.db");
            logger.info("=".repeat(60));

            return true;

        } catch (Exception e) {
            logger.error("Autonomous mode error: " + e.getMessage());
            return false;
        }
    }

    public void shutdown() {
        if (executor != null) executor.shutdownNow();
    }

    private boolean[] processItemPipeline(int organizerId, String taskText,
                                           String workerTemplate, String validatorTemplate,
                                           String compactTemplate) throws Exception {
        String failureContext = "";

        for (int attempt = 1; attempt <= config.maxAttempts; attempt++) {
            // --- WORKER phase ---
            logger.worker("Worker attempt " + attempt + "/" + config.maxAttempts
                    + " for item " + organizerId);

            Map<String, String> workerReplacements = new HashMap<>();
            String taskWithContext = taskText;
            if (!failureContext.isEmpty()) {
                taskWithContext = taskText + "\n\n## Previous Attempt Feedback (attempt "
                        + (attempt - 1) + " failed)\n" + failureContext;
            }
            workerReplacements.put("{{TASK}}", taskWithContext);

            Instant wStart = Instant.now();
            PhaseResult workerResult = PhaseOrchestrator.runPhase(
                    workerTemplate, workerReplacements, logger, "WORKER",
                    "Worker (attempt " + attempt + ")", bartDir);
            Instant wEnd = Instant.now();

            db.savePhaseOutput(organizerId, "WORKER", attempt,
                    workerTemplate.replace("{{TASK}}", taskWithContext),
                    workerResult.output,
                    workerResult.success ? ClaudeInvoker.SIGNAL_TASK_DONE : ClaudeInvoker.SIGNAL_TASK_FAILED,
                    workerResult.success ? null : workerResult.reason,
                    workerResult.success, wStart, wEnd);

            if (!workerResult.success) {
                failureContext = PhaseOrchestrator.compactFailure(
                        "WORKER", workerResult.reason, workerResult.output, compactTemplate, logger, bartDir);
                logger.error("Worker failed: " + workerResult.reason);
                continue;
            }

            // --- VALIDATOR phase ---
            logger.validator("Validator attempt " + attempt + "/" + config.maxAttempts
                    + " for item " + organizerId);

            Map<String, String> validatorReplacements = new HashMap<>();
            validatorReplacements.put("{{TASK}}", taskText);
            validatorReplacements.put("{{WORKER_RESULT}}", workerResult.output);

            Instant vStart = Instant.now();
            PhaseResult validatorResult = PhaseOrchestrator.runPhase(
                    validatorTemplate, validatorReplacements, logger, "VALIDATOR",
                    "Validator (attempt " + attempt + ")", bartDir);
            Instant vEnd = Instant.now();

            db.savePhaseOutput(organizerId, "VALIDATOR", attempt,
                    validatorTemplate
                            .replace("{{TASK}}", taskText)
                            .replace("{{WORKER_RESULT}}", workerResult.output),
                    validatorResult.output,
                    validatorResult.success ? ClaudeInvoker.SIGNAL_TASK_DONE : ClaudeInvoker.SIGNAL_TASK_FAILED,
                    validatorResult.success ? null : validatorResult.reason,
                    validatorResult.success, vStart, vEnd);

            if (!validatorResult.success) {
                failureContext = PhaseOrchestrator.compactFailure(
                        "VALIDATOR", validatorResult.reason, validatorResult.output,
                        compactTemplate, logger, bartDir);
                logger.error("Validator failed: " + validatorResult.reason);
                continue;
            }

            // Both phases succeeded
            logger.info("Item " + organizerId + " completed successfully (attempt " + attempt + ")");
            return new boolean[]{true, true, true};
        }

        logger.error("Item " + organizerId + " failed after " + config.maxAttempts + " attempts");
        return new boolean[]{false, false, false};
    }

    private String buildTaskDescription(Map<String, Object> item) {
        Object idObj   = item.get("organizer_id");
        Object urlObj  = item.get("url");
        Object annObj  = item.get("annotations");

        String id   = idObj  != null ? idObj.toString() : "?";
        String url  = urlObj != null ? urlObj.toString() : "unknown";
        String ann  = annObj != null ? annObj.toString().strip() : "";

        String host = url;
        try {
            host = new URI(url).getHost();
            if (host == null || host.isEmpty()) host = url;
        } catch (Exception ignored) {}

        String summary = "";
        if (!ann.isEmpty()) {
            String firstLine = ann.split("\n")[0].strip();
            // Strip markdown headers
            firstLine = firstLine.replaceAll("^#+\\s*", "");
            summary = firstLine;
        }

        return summary.isEmpty()
                ? "Audit organizer item " + id + " (" + host + ")"
                : "Audit organizer item " + id + " (" + host + "): " + summary;
    }

    private String readTemplate(String filename) throws Exception {
        Path path = bartDir.resolve("prompts").resolve(filename);
        return Files.readString(path);
    }
}
