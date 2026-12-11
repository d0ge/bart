import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientSseClientTransport;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.Test;

import java.time.Duration;

public class MCPClientTest {
    @Test
    public void mcp() {

        HttpClientSseClientTransport transport = HttpClientSseClientTransport.builder("http://127.0.0.1:1337").build();

        McpSyncClient client = McpClient.sync(transport)
                .requestTimeout(Duration.ofSeconds(10))
                .capabilities(McpSchema.ClientCapabilities.builder()
                        .build())
                .build();
        client.initialize();

        McpSchema.ListToolsResult tools = client.listTools();
        for (var tool : tools.tools()) {
            System.out.println(tool.name());
        }

        McpSchema.CallToolResult result = client.callTool(
                new McpSchema.CallToolRequest(McpJsonDefaults.getMapper(),"organizer_items","{\"id\":1}")
        );
        if (!result.isError()) {
            McpSchema.TextContent content = (McpSchema.TextContent) result.content().getFirst();
            System.out.println(content.text());
        }

        client.closeGracefully();
    }
}
