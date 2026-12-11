package burp.mcp.tools;

import burp.mcp.adapters.DataSourceAdapter;
import burp.mcp.adapters.DataSourceException;
import burp.mcp.adapters.DataSourceRegistry;
import burp.mcp.helpers.FileHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.spec.McpSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


public final class OrganizerTools {

    private static final Logger log = LoggerFactory.getLogger(OrganizerTools.class);

    private OrganizerTools() {}

    public static McpServerFeatures.SyncToolSpecification items() throws IOException {
        // Step 1: Load the JSON schema for the tool input arguments.
        final String schema = FileHelper.readResourceAsString("schema/organizer_items.json");

        // Step 2: Create a tool with name, description, and JSON schema.
        McpSchema.Tool tool =
                McpSchema.Tool.builder()
                        .name("organizer_items")
                        .title("Organizer Items")
                        .description("Retrieve Request Response items from Organizer." +
                                "Returns item details including requests, responses and annotations")
                        .inputSchema(McpJsonDefaults.getMapper(), schema)
                        .build();

        // Step 3: Create a tool specification with the tool and the call function.
        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(tool)
                .callHandler(
                        (exchange, request) -> {
                            Map<String, Object> arguments = request.arguments();

                            // Build filter args map
                            Map<String, Object> filterArgs = new HashMap<>();
                            for (String key : List.of("id", "from", "to", "limit")) {
                                if (arguments.containsKey(key)) filterArgs.put(key, arguments.get(key));
                            }

                            DataSourceAdapter<?, ?> adapter = DataSourceRegistry.getInstance().getAdapter("organizer");

                            try {
                                // Cast to typed adapter for proper generics handling
                                @SuppressWarnings("unchecked")
                                DataSourceAdapter<Object, Map<String, Object>> typedAdapter =
                                        (DataSourceAdapter<Object, Map<String, Object>>) adapter;

                                // Get items and convert to maps
                                List<Object> items = typedAdapter.getItems(filterArgs);
                                List<Map<String, Object>> itemMaps = typedAdapter.itemsToMaps(items);

                                // Build response
                                Map<String, Object> response = new HashMap<>();
                                response.put("count", itemMaps.size());
                                response.put("items", itemMaps);

                                // Convert to JSON string
                                ObjectMapper objectMapper = new ObjectMapper();
                                String jsonResponse = objectMapper.writerWithDefaultPrettyPrinter()
                                        .writeValueAsString(response);

                                return ToolSupport.success(jsonResponse);

                            } catch (IllegalArgumentException e) {
                                return ToolSupport.error("Invalid filter arguments: " + e.getMessage());
                            } catch (DataSourceException e) {
                                log.error("Error retrieving organizer items", e);
                                return ToolSupport.error("Error retrieving items: " + e.getMessage());
                            } catch (Exception e) {
                                log.error("Unexpected error processing organizer_items request", e);
                                return ToolSupport.error("Unexpected error: " + e.getMessage());
                            }
                        })
                .build();
    }
}