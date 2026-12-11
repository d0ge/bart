package burp.bart;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientSseClientTransport;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.spec.McpSchema;

import burp.Main;

import java.nio.file.Files;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class McpFetcher {
    private static final ObjectMapper mapper = new ObjectMapper();
    private static final int PAGE_SIZE = 50;

    private static String readProxyUrl() throws Exception {
        String json = Files.readString(Main.resolveBartDir().resolve(".mcp.json"));
        JsonNode root = mapper.readTree(json);
        return root.path("mcpServers").path("proxy").path("url").asText();
    }

    public static List<Map<String, Object>> fetchItems(ProgressLogger logger) {
        String proxyUrl;
        try {
            proxyUrl = readProxyUrl();
        } catch (Exception e) {
            logger.error("Failed to read .mcp.json: " + e.getMessage());
            return List.of();
        }

        String baseUrl = proxyUrl.replaceAll("/sse$", "");
        logger.info("Connecting to MCP server at: " + baseUrl);

        HttpClientSseClientTransport transport =
                HttpClientSseClientTransport.builder(baseUrl).build();
        McpSyncClient client = McpClient.sync(transport)
                .requestTimeout(Duration.ofSeconds(30))
                .build();

        try {
            client.initialize();
            return doFetch(client, logger);
        } catch (Exception e) {
            logger.error("MCP fetch error: " + e.getMessage());
            return List.of();
        } finally {
            try { client.closeGracefully(); } catch (Exception ignored) {}
        }
    }

    private static List<Map<String, Object>> doFetch(McpSyncClient client, ProgressLogger logger) {
        List<Map<String, Object>> all = new ArrayList<>();
        int from = 0;

        while (true) {
            String args = String.format("{\"from\":%d,\"limit\":%d}", from, PAGE_SIZE);
            McpSchema.CallToolResult result;
            try {
                result = client.callTool(
                        new McpSchema.CallToolRequest(McpJsonDefaults.getMapper(), "organizer_items", args));
            } catch (Exception e) {
                break;
            }

            if (result.isError()) break;

            List<McpSchema.Content> content = result.content();
            if (content == null || content.isEmpty()) break;

            String text = ((McpSchema.TextContent) content.get(0)).text();
            if (text == null || text.isBlank()) break;

            JsonNode data;
            try {
                data = mapper.readTree(text);
            } catch (Exception e) {
                break;
            }

            JsonNode itemsNode = data.path("items");
            if (!itemsNode.isArray() || itemsNode.isEmpty()) break;

            int maxId = from;
            for (JsonNode node : itemsNode) {
                Map<String, Object> item = new HashMap<>();
                if (node.has("id")) {
                    int id = node.get("id").asInt();
                    item.put("id", id);
                    if (id > maxId) maxId = id;
                }
                if (node.has("url"))         item.put("url", node.get("url").asText(""));
                if (node.has("annotations")) item.put("annotations", node.get("annotations").asText(""));
                if (node.has("method"))      item.put("method", node.get("method").asText(""));
                if (node.has("status_code")) item.put("status_code", node.get("status_code").asInt());
                all.add(item);
            }

            logger.info("Fetched " + all.size() + " items so far...");

            if (itemsNode.size() < PAGE_SIZE) break;
            from = maxId + 1;
        }

        return all;
    }
}
