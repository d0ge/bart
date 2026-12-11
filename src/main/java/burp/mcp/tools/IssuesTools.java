package burp.mcp.tools;

import burp.api.montoya.http.message.HttpRequestResponse;
import burp.api.montoya.scanner.audit.issues.AuditIssueConfidence;
import burp.api.montoya.scanner.audit.issues.AuditIssueSeverity;
import burp.issues.Issue;
import burp.issues.IssueStore;
import burp.mcp.adapters.DataSourceAdapter;
import burp.mcp.adapters.DataSourceException;
import burp.mcp.adapters.DataSourceRegistry;
import burp.mcp.helpers.FileHelper;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.spec.McpSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.List;
import java.util.Map;

public final class IssuesTools {

    private static final Logger log = LoggerFactory.getLogger(IssuesTools.class);

    private IssuesTools() {}

    public static McpServerFeatures.SyncToolSpecification createIssue() throws IOException {
        final String schema = FileHelper.readResourceAsString("schema/create_issue.json");

        McpSchema.Tool tool = McpSchema.Tool.builder()
                .name("create_issue")
                .title("Create Issue from Source Item")
                .description("Create a custom issue in the Issues tab using a request/response from a data source as evidence.")
                .inputSchema(McpJsonDefaults.getMapper(), schema)
                .build();

        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(tool)
                .callHandler((exchange, request) -> {
                    Map<String, Object> args = request.arguments();

                    // Required: source
                    Object sourceObj = args.get("source");
                    if (sourceObj == null || sourceObj.toString().isBlank()) {
                        return ToolSupport.error("Missing required parameter 'source'");
                    }
                    String source = sourceObj.toString();

                    // Required: id
                    Object id = args.get("id");
                    if (id == null) {
                        return ToolSupport.error("Missing required parameter 'id'");
                    }

                    // Required: name
                    Object nameObj = args.get("name");
                    if (nameObj == null || nameObj.toString().isBlank()) {
                        return ToolSupport.error("Missing required parameter 'name'");
                    }

                    // Required: severity
                    Object severityObj = args.get("severity");
                    if (severityObj == null || severityObj.toString().isBlank()) {
                        return ToolSupport.error("Missing required parameter 'severity'");
                    }
                    AuditIssueSeverity severity;
                    try {
                        severity = AuditIssueSeverity.valueOf(severityObj.toString());
                    } catch (IllegalArgumentException e) {
                        return ToolSupport.error("Invalid severity '" + severityObj + "'. Valid values: HIGH, MEDIUM, LOW, INFORMATION, FALSE_POSITIVE");
                    }

                    // Required: confidence
                    Object confidenceObj = args.get("confidence");
                    if (confidenceObj == null || confidenceObj.toString().isBlank()) {
                        return ToolSupport.error("Missing required parameter 'confidence'");
                    }
                    AuditIssueConfidence confidence;
                    try {
                        confidence = AuditIssueConfidence.valueOf(confidenceObj.toString());
                    } catch (IllegalArgumentException e) {
                        return ToolSupport.error("Invalid confidence '" + confidenceObj + "'. Valid values: CERTAIN, FIRM, TENTATIVE");
                    }

                    // Fetch request/response from the data source
                    HttpRequestResponse rr;
                    try {
                        DataSourceRegistry registry = DataSourceRegistry.getInstance();
                        DataSourceAdapter<?, ?> adapter = registry.getAdapter(source);
                        if (adapter == null) {
                            String availableSources = registry.getRegisteredSources().stream()
                                    .sorted()
                                    .collect(java.util.stream.Collectors.joining(", "));
                            return ToolSupport.error(String.format(
                                    "Unknown data source '%s'. Available sources: %s", source, availableSources));
                        }

                        rr = adapter.getRequestResponseById(id);
                    } catch (DataSourceException e) {
                        return ToolSupport.error("Failed to retrieve item from source '" + source + "': " + e.getMessage());
                    }

                    // Derive host and path from the request
                    String host = rr.request().httpService() != null
                            ? rr.request().httpService().host()
                            : rr.request().headerValue("Host");
                    String path = rr.request().path();

                    // Optional text fields
                    String description = getString(args, "description");
                    String detail = getString(args, "detail");
                    String background = getString(args, "background");
                    String remediation = getString(args, "remediation");
                    String remediationBackground = getString(args, "remediation_background");

                    List<String> references = List.of();
                    if (args.containsKey("references") && args.get("references") instanceof List<?> rawRefs) {
                        references = rawRefs.stream().map(Object::toString).toList();
                    }

                    Issue.Builder builder = Issue.builder()
                            .name(nameObj.toString())
                            .host(host)
                            .path(path)
                            .severity(severity)
                            .confidence(confidence)
                            .description(description)
                            .detail(detail)
                            .background(background)
                            .remediation(remediation)
                            .remediationBackground(remediationBackground)
                            .references(references)
                            .request(rr.request());

                    if (rr.hasResponse()) {
                        builder.response(rr.response());
                    }

                    Issue created = IssueStore.getInstance().add(builder.build());

                    return ToolSupport.success("created id=" + created.id());
                })
                .build();
    }

    public static McpServerFeatures.SyncToolSpecification updateIssue() throws IOException {
        final String schema = FileHelper.readResourceAsString("schema/update_issue.json");

        McpSchema.Tool tool = McpSchema.Tool.builder()
                .name("update_issue")
                .title("Update Custom Issue")
                .description("Update metadata of an existing custom issue. Only supplied fields are changed; request/response evidence is preserved.")
                .inputSchema(McpJsonDefaults.getMapper(), schema)
                .build();

        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(tool)
                .callHandler((exchange, request) -> {
                    Map<String, Object> args = request.arguments();

                    Object idObj = args.get("id");
                    if (idObj == null) {
                        return ToolSupport.error("Missing required parameter 'id'");
                    }
                    int id;
                    try {
                        id = idObj instanceof Number num ? num.intValue() : Integer.parseInt(idObj.toString());
                    } catch (NumberFormatException e) {
                        return ToolSupport.error("Invalid id: must be an integer");
                    }

                    AuditIssueSeverity severity = null;
                    if (args.containsKey("severity") && args.get("severity") != null) {
                        try {
                            severity = AuditIssueSeverity.valueOf(args.get("severity").toString());
                        } catch (IllegalArgumentException e) {
                            return ToolSupport.error("Invalid severity '" + args.get("severity") + "'. Valid values: HIGH, MEDIUM, LOW, INFORMATION, FALSE_POSITIVE");
                        }
                    }

                    AuditIssueConfidence confidence = null;
                    if (args.containsKey("confidence") && args.get("confidence") != null) {
                        try {
                            confidence = AuditIssueConfidence.valueOf(args.get("confidence").toString());
                        } catch (IllegalArgumentException e) {
                            return ToolSupport.error("Invalid confidence '" + args.get("confidence") + "'. Valid values: CERTAIN, FIRM, TENTATIVE");
                        }
                    }

                    List<String> references = List.of();
                    if (args.containsKey("references") && args.get("references") instanceof List<?> rawRefs) {
                        references = rawRefs.stream().map(Object::toString).toList();
                    }

                    // Optional: replace request/response evidence from a data source
                    HttpRequestResponse updatedRr = null;
                    String updatedSource = getString(args, "updated_source");
                    Object updatedIdObj = args.get("updated_id");
                    if (updatedSource != null && updatedIdObj != null) {
                        try {
                            DataSourceRegistry registry = DataSourceRegistry.getInstance();
                            DataSourceAdapter<?, ?> adapter = registry.getAdapter(updatedSource);
                            if (adapter == null) {
                                String availableSources = registry.getRegisteredSources().stream()
                                        .sorted()
                                        .collect(java.util.stream.Collectors.joining(", "));
                                return ToolSupport.error(String.format(
                                        "Unknown data source '%s'. Available sources: %s", updatedSource, availableSources));
                            }
                            updatedRr = adapter.getRequestResponseById(updatedIdObj);
                        } catch (DataSourceException e) {
                            return ToolSupport.error("Failed to retrieve item from source '" + updatedSource + "': " + e.getMessage());
                        }
                    } else if (updatedSource != null || updatedIdObj != null) {
                        return ToolSupport.error("Both 'updated_source' and 'updated_id' must be provided together");
                    }

                    Issue.Builder patchBuilder = Issue.builder()
                            .name(getString(args, "name"))
                            .severity(severity)
                            .confidence(confidence)
                            .description(getString(args, "description"))
                            .detail(getString(args, "detail"))
                            .background(getString(args, "background"))
                            .remediation(getString(args, "remediation"))
                            .remediationBackground(getString(args, "remediation_background"))
                            .references(references);

                    if (updatedRr != null) {
                        patchBuilder.request(updatedRr.request());
                        if (updatedRr.hasResponse()) {
                            patchBuilder.response(updatedRr.response());
                        }
                        String updatedHost = updatedRr.request().httpService() != null
                                ? updatedRr.request().httpService().host()
                                : updatedRr.request().headerValue("Host");
                        patchBuilder.host(updatedHost);
                        patchBuilder.path(updatedRr.request().path());
                    }

                    Issue patch = patchBuilder.build();

                    Issue updated = IssueStore.getInstance().update(id, patch);
                    if (updated == null) {
                        return ToolSupport.error("No issue found with id " + id);
                    }

                    return ToolSupport.success("updated id=" + updated.id());
                })
                .build();
    }

    private static String getString(Map<String, Object> args, String key) {
        Object val = args.get(key);
        return val != null ? val.toString() : null;
    }
}
