package burp;

import burp.api.montoya.BurpExtension;
import burp.api.montoya.MontoyaApi;
import burp.api.montoya.http.message.HttpRequestResponse;
import burp.api.montoya.persistence.PersistedList;
import burp.api.montoya.persistence.PersistedObject;
import burp.issues.IssueStore;
import burp.contextmenu.McpContextMenuProvider;
import burp.issues.IssuesTab;
import burp.mcp.McpSseServer;
import burp.repeater.RepeaterTab;

import java.io.IOException;

public class MCPServerExtension implements BurpExtension {
    private McpSseServer mcpServer;
    private MontoyaApi api;

    @Override
    public void initialize(MontoyaApi montoyaApi) {
        this.api = montoyaApi;
        ApiHolder.set(montoyaApi);

        montoyaApi.extension().setName("BART");

        PersistedObject data = montoyaApi.persistence().extensionData();
        PersistedList<HttpRequestResponse> list = data.getHttpRequestResponseList("custom_issues");
        if (list == null) {
            list = PersistedList.persistedHttpRequestResponseList();
            data.setHttpRequestResponseList("custom_issues", list);
        }
        IssueStore.getInstance().init(list);

        montoyaApi.userInterface().registerSuiteTab("Issues", new IssuesTab(montoyaApi));
        montoyaApi.userInterface().registerSuiteTab("BART", new RepeaterTab(montoyaApi));
        montoyaApi.userInterface().registerContextMenuItemsProvider(new McpContextMenuProvider());

        startMcpServer();

        api.extension().registerUnloadingHandler(this::cleanup);
    }

    private void startMcpServer() {
        try {
            int MCP_SERVER_PORT = 1337;
            api.logging().logToOutput("Starting MCP server on port " + MCP_SERVER_PORT + "...");

            mcpServer = new McpSseServer();
            mcpServer.startAsync(MCP_SERVER_PORT);

            api.logging().logToOutput("MCP server started successfully on http://127.0.0.1:" + MCP_SERVER_PORT);
            api.logging().raiseInfoEvent("MCP server started on port " + MCP_SERVER_PORT);

        } catch (IOException e) {
            String errorMsg = "Failed to start MCP server: " + e.getMessage();
            api.logging().logToError(errorMsg, e);
            api.logging().raiseErrorEvent(errorMsg);
            api.logging().logToError("Extension will continue without MCP server");
        } catch (Exception e) {
            String errorMsg = "Unexpected error starting MCP server: " + e.getMessage();
            api.logging().logToError(errorMsg, e);
            api.logging().raiseCriticalEvent(errorMsg);
        }
    }


    private void cleanup() {
        if (mcpServer != null) {
            api.logging().logToOutput("Stopping MCP server...");
            mcpServer.stop();
            api.logging().logToOutput("MCP server stopped");
        }
    }
}