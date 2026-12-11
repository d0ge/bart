package burp;

import burp.bart.AutonomousRunner;
import burp.bart.BartConfig;
import burp.bart.DatabaseManager;
import burp.bart.ProgressLogger;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public class Main {
    public static Path resolveBartDir() {
        Path cwd = Paths.get("").toAbsolutePath().resolve(".bart");
        if (Files.isDirectory(cwd)) return cwd;
        return Path.of(System.getProperty("user.home"), ".bart");
    }

    public static void main(String[] args) throws Exception {
        var bartDir = resolveBartDir();
        BartConfig config = BartConfig.load(bartDir);
        ProgressLogger logger = new ProgressLogger("autonomous", config.noColor, config.debug);

        try (DatabaseManager db = new DatabaseManager("autonomous.db")) {
            AutonomousRunner runner = new AutonomousRunner(config, logger, bartDir, db);

            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                logger.info("Shutdown signal received — stopping workers...");
                runner.shutdown();
                logger.info("Database state preserved");
                logger.close();
            }));

            boolean ok = runner.run();
            logger.summary();
            System.exit(ok ? 0 : 1);
        }
    }
}
