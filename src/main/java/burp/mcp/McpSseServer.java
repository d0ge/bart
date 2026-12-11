package burp.mcp;

import burp.mcp.adapters.IssueAdapter;
import burp.mcp.adapters.DataSourceRegistry;
import burp.mcp.adapters.OrganizerAdapter;
import burp.mcp.adapters.RepeaterAdapter;
import burp.mcp.tools.RepeaterTools;
import burp.mcp.tools.OrganizerTools;
import burp.mcp.tools.IssuesTools;
import io.modelcontextprotocol.json.McpJsonMapper;
import io.modelcontextprotocol.json.McpJsonMapperSupplier;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpSyncServer;
import io.modelcontextprotocol.server.transport.HttpServletSseServerTransportProvider;
import io.modelcontextprotocol.spec.McpSchema;

import java.io.IOException;
import java.time.Duration;
import java.util.ServiceLoader;

public class McpSseServer {

    /**
     * The HTTP SSE transport provider for handling server-sent events.
     */
    private HttpServletSseServerTransportProvider transport;

    /**
     * The MCP sync server instance that handles protocol communication.
     */
    private McpSyncServer mcpSyncServer;

    /**
     * The HTTP server instance for lifecycle management.
     */
    private HttpServer httpServer;

    /**
     * Flag indicating whether the server is running.
     */
    private volatile boolean running = false;

    public McpSseServer() {
    }


    /**
     * Initialize the HTTP SSE MCP server with the required capabilities and transport provider.
     * Configures the server to support resources, prompts, and tools for filesystem operations.
     */
    public void initialize() {

        Thread.currentThread().setContextClassLoader(
                getClass().getClassLoader()
        );

        McpSchema.ServerCapabilities serverCapabilities =
                McpSchema.ServerCapabilities.builder()
                        .resources(true, true)
                        .prompts(true)
                        .tools(true)
                        .build();

        McpJsonMapper mapper =
                ServiceLoader
                        .load(McpJsonMapperSupplier.class, getClass().getClassLoader())
                        .findFirst()
                        .orElseThrow(() -> new IllegalStateException("No JSON mapper supplier"))
                        .get();

        transport = HttpServletSseServerTransportProvider.builder()
                .messageEndpoint(ServerInfo.MESSAGE_ENDPOINT)
                .keepAliveInterval(Duration.ofSeconds(1))
                .jsonMapper(mapper)
                .build();

        mcpSyncServer =
                McpServer.sync(transport)
                        .serverInfo(ServerInfo.NAME, ServerInfo.VERSION)
                        .requestTimeout(ServerInfo.REQUEST_TIMEOUT)
                        .instructions(ServerInfo.INSTRUCTIONS)
                        .capabilities(serverCapabilities)
                        .build();

        registerAdapters();
    }

    /**
     * Registers data source adapters with the DataSourceRegistry.
     * This enables tools to access Burp Suite data sources (Organizer, Proxy, etc.).
     */
    private void registerAdapters() {
        DataSourceRegistry registry = DataSourceRegistry.getInstance();
        registry.register(new OrganizerAdapter());
        registry.register(new IssueAdapter());
        registry.register(new RepeaterAdapter());
    }

    /**
     * Starts the MCP server using Jetty's internal thread pool.
     * This method is non-blocking and returns immediately. Jetty manages its own
     * threads for handling HTTP requests and SSE connections.
     *
     * @param port the port number to bind the server to
     * @throws IOException           if an I/O error occurs during server initialization
     * @throws IllegalStateException if the server is already running
     */
    public void startAsync(int port) throws IOException {
        if (running) {
            throw new IllegalStateException("Server is already running");
        }

        initialize();
        mcpSyncServer.addTool(OrganizerTools.items());
        mcpSyncServer.addTool(RepeaterTools.sendRequest());
        mcpSyncServer.addTool(RepeaterTools.sendRawRequest());
        mcpSyncServer.addTool(RepeaterTools.sendRawHttp2Request());
        mcpSyncServer.addTool(RepeaterTools.searchRepeater());
        mcpSyncServer.addTool(IssuesTools.createIssue());
        mcpSyncServer.addTool(IssuesTools.updateIssue());

        httpServer = new HttpServer();
        httpServer.use(transport).bind(port).start();
        running = true;
    }

    public void stop() {
        if (!running) {
            return;
        }

        running = false;

        if (httpServer != null) {
            try {
                httpServer.stop();
            } catch (Exception ignored) {
            }
        }
    }
}