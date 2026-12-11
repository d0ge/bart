package burp.bart;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;

@JsonIgnoreProperties(ignoreUnknown = true)
public class BartConfig {
    public int maxAttempts = 3;
    public int workerCount = 1;
    public boolean debug = false;
    public boolean noColor = false;

    public static BartConfig load(Path bartDir) {
        Path configPath = bartDir.resolve("config.json");
        if (!Files.exists(configPath)) {
            return new BartConfig();
        }
        try {
            return new ObjectMapper().readValue(configPath.toFile(), BartConfig.class);
        } catch (Exception e) {
            return new BartConfig();
        }
    }
}
