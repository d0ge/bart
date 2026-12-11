package burp.mcp.tools;

import io.modelcontextprotocol.spec.McpSchema;

import java.util.List;

final class ToolSupport {

    private ToolSupport() {}

    static McpSchema.CallToolResult result(String result, boolean isError) {
        McpSchema.Content content = new McpSchema.TextContent(result);
        return McpSchema.CallToolResult.builder().content(List.of(content)).isError(isError).build();
    }

    static McpSchema.CallToolResult success(String result) {
        return result(result, false);
    }

    static McpSchema.CallToolResult error(String result) {
        return result(result, true);
    }
}