package burp.mcp;

import java.time.Duration;

public interface ServerInfo {
    /**
     * The name of the server application.
     */
    String NAME = "bart-mcp-server";

    /**
     * The version of the server application.
     */
    String VERSION = "0.0.1";

    /**
     * Instructions or description of the server application.
     */
    String INSTRUCTIONS = "Burp MCP Server";

    /**
     * The timeout duration for server requests.
     */
    Duration REQUEST_TIMEOUT = Duration.ofSeconds(30);

    /**
     * The endpoint path for handling MCP messages.
     */
    String MESSAGE_ENDPOINT = "/mcp/message";

    /**
     * The base endpoint path for MCP services.
     */
    String MCP_ENDPOINT = "/mcp";

    /**
     * The endpoint path for Server-Sent Events (SSE).
     */
    String SSE_ENDPOINT = "/sse";
}