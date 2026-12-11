package burp.mcp.tools;

import burp.ApiHolder;
import burp.api.montoya.http.HttpMode;
import burp.api.montoya.http.HttpService;
import burp.api.montoya.http.RequestOptions;
import burp.api.montoya.http.message.HttpHeader;
import burp.api.montoya.http.message.HttpRequestResponse;
import burp.api.montoya.http.message.requests.HttpRequest;
import burp.repeater.RepeaterSource;
import burp.repeater.RepeaterStore;
import burp.mcp.adapters.DataSourceAdapter;
import burp.mcp.adapters.DataSourceException;
import burp.mcp.adapters.DataSourceRegistry;
import burp.mcp.helpers.FileHelper;
import burp.mcp.helpers.MarkdownFormatter;
import burp.mcp.helpers.RepeaterSearcher;
import burp.mcp.helpers.RequestModifier;
import io.modelcontextprotocol.json.McpJsonDefaults;
import io.modelcontextprotocol.server.McpServerFeatures;
import io.modelcontextprotocol.spec.McpSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;


public final class RepeaterTools {

    private static final Logger log = LoggerFactory.getLogger(RepeaterTools.class);

    private RepeaterTools() {}

    public static McpServerFeatures.SyncToolSpecification sendRequest() throws IOException {
        // Step 1: Load the JSON schema for the tool input arguments.
        final String schema = FileHelper.readResourceAsString("schema/send_request.json");

        // Step 2: Create a tool with name, description, and JSON schema.
        McpSchema.Tool tool =
                McpSchema.Tool.builder()
                        .name("send_request")
                        .title("Send Request Using MCP Repeater")
                        .description("Retrieve a request by source and ID, optionally modify method, path, " +
                                "parameters, headers, or body, send it, and return the request and response formatted in markdown. " +
                                "Supported sources: organizer, repeater, issues.")
                        .inputSchema(McpJsonDefaults.getMapper(), schema)
                        .build();

        // Step 3: Create a tool specification with the tool and the call function.
        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(tool)
                .callHandler(
                        (exchange, request) -> {
                            Map<String, Object> arguments = request.arguments();

                            // Extract source parameter (required)
                            Object sourceObj = arguments.get("source");
                            if (sourceObj == null || sourceObj.toString().isBlank()) {
                                return ToolSupport.error("Missing required parameter 'source'");
                            }
                            String source = sourceObj.toString();

                            // Extract id parameter (required)
                            Object idObj = arguments.get("id");
                            if (idObj == null) {
                                return ToolSupport.error("Missing required parameter 'id'");
                            }

                            // Pass id as-is to the adapter (supports both integer and Base36 string formats)
                            Object id = idObj;

                            // Get adapter from registry
                            DataSourceRegistry registry = DataSourceRegistry.getInstance();
                            DataSourceAdapter<?, ?> adapter = registry.getAdapter(source);

                            if (adapter == null) {
                                String availableSources = registry.getRegisteredSources().stream()
                                        .sorted()
                                        .collect(Collectors.joining(", "));
                                return ToolSupport.error(String.format(
                                        "Unknown data source '%s'. Available sources: %s",
                                        source, availableSources));
                            }

                            try {
                                // Get the original request
                                HttpRequest httpRequest = adapter.getRequestResponseById(id).request();

                                // Apply method modification if provided
                                if (arguments.containsKey("method")) {
                                    String method = arguments.get("method").toString();
                                    if (method != null && !method.isBlank()) {
                                        httpRequest = httpRequest.withMethod(method);
                                    }
                                }

                                // Apply path modification if provided (removes all URL parameters)
                                if (arguments.containsKey("path")) {
                                    String path = arguments.get("path").toString();
                                    if (path != null && !path.isBlank()) {
                                        httpRequest = RequestModifier.changePath(httpRequest, path);
                                    }
                                }

                                // Apply body modification if provided
                                if (arguments.containsKey("body")) {
                                    String body = arguments.get("body").toString();
                                    if (body != null) {
                                        httpRequest = httpRequest.withBody(body);
                                    }
                                }

                                // Apply parameter modification if provided
                                if (arguments.containsKey("parameter")) {
                                    @SuppressWarnings("unchecked")
                                    Map<String, Object> paramMap = (Map<String, Object>) arguments.get("parameter");

                                    String paramType = (String) paramMap.get("type");
                                    String paramName = (String) paramMap.get("name");
                                    String paramValue = (String) paramMap.get("value");

                                    httpRequest = RequestModifier.modifyRequest(
                                            httpRequest, paramType, paramName, paramValue);
                                }

                                // Apply header modifications if provided
                                if (arguments.containsKey("headers")) {
                                    @SuppressWarnings("unchecked")
                                    List<Map<String, Object>> headersList =
                                            (List<Map<String, Object>>) arguments.get("headers");

                                    for (Map<String, Object> headerMap : headersList) {
                                        String action = (String) headerMap.get("action");
                                        String headerName = (String) headerMap.get("name");
                                        String headerValue = (String) headerMap.get("value");

                                        httpRequest = RequestModifier.modifyHeader(
                                                httpRequest, action, headerName, headerValue);
                                    }
                                }

                                // Send the request
                                long start = System.currentTimeMillis();
                                HttpRequestResponse result = ApiHolder.get().http().sendRequest(httpRequest);
                                long responseTimeMs = System.currentTimeMillis() - start;
                                RepeaterStore.getInstance().add(result.request(),
                                        result.hasResponse() ? result.response() : null,
                                        responseTimeMs, RepeaterSource.MCP);

                                // Format response as markdown
                                StringBuilder markdown = new StringBuilder();
                                markdown.append("### Request\n");

                                // Add request
                                markdown.append(MarkdownFormatter.formatRequest(result.request()));

                                // Add response if available
                                if (result.hasResponse()) {
                                    markdown.append("### Response\n");
                                    markdown.append(MarkdownFormatter.formatResponse(result.response()));
                                } else {
                                    markdown.append("## No response received\n");
                                }
                                return ToolSupport.success(markdown.toString());

                            } catch (IllegalArgumentException e) {
                                return ToolSupport.error("Invalid parameter: " + e.getMessage());
                            } catch (DataSourceException e) {
                                log.error("Error retrieving or sending request from source '{}'", source, e);
                                return ToolSupport.error("Error processing request: " + e.getMessage());
                            } catch (Exception e) {
                                log.error("Unexpected error processing send_http_request", e);
                                return ToolSupport.error("Unexpected error: " + e.getMessage());
                            }
                        })
                .build();
    }

    public static McpServerFeatures.SyncToolSpecification sendRawRequest() throws IOException {
        final String schema = FileHelper.readResourceAsString("schema/send_raw_request.json");

        McpSchema.Tool tool =
                McpSchema.Tool.builder()
                        .name("send_raw_request")
                        .title("Send Raw HTTP/1.1 Request")
                        .description("Send a raw HTTP/1.1 request to a specified host and port, " +
                                "and return the request and response formatted in markdown. " +
                                "Provide the full raw HTTP/1.1 request text and the target service details.")
                        .inputSchema(McpJsonDefaults.getMapper(), schema)
                        .build();

        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(tool)
                .callHandler((exchange, request) -> {
                    Map<String, Object> arguments = request.arguments();

                    Object rawObj = arguments.get("raw_request");
                    if (rawObj == null || rawObj.toString().isBlank()) {
                        return ToolSupport.error("Missing required parameter 'raw_request'");
                    }
                    String rawRequest = rawObj.toString();

                    @SuppressWarnings("unchecked")
                    Map<String, Object> serviceMap = (Map<String, Object>) arguments.get("httpService");
                    if (serviceMap == null) {
                        return ToolSupport.error("Missing required parameter 'httpService'");
                    }

                    Object hostObj = serviceMap.get("host");
                    Object portObj = serviceMap.get("port");
                    if (hostObj == null || hostObj.toString().isBlank()) {
                        return ToolSupport.error("Missing required field 'httpService.host'");
                    }
                    if (portObj == null) {
                        return ToolSupport.error("Missing required field 'httpService.port'");
                    }

                    String host = hostObj.toString();
                    int port = ((Number) portObj).intValue();
                    boolean secure = serviceMap.containsKey("secure")
                            && Boolean.TRUE.equals(serviceMap.get("secure"));

                    try {

                        rawRequest = rawRequest
                                .replace("\\r\\n", "\r\n")
                                .replace("\\r", "\r")
                                .replace("\\n", "\n");
                        rawRequest = rawRequest
                                .replace("\r\n", "\n")
                                .replace("\r", "\n");
                        rawRequest = rawRequest.replace("\n", "\r\n");

                        HttpService httpService = HttpService.httpService(host, port, secure);
                        HttpRequest httpRequest = withDefaultHeaders(
                                HttpRequest.httpRequest(httpService, rawRequest));

                        long start = System.currentTimeMillis();
                        HttpRequestResponse result = ApiHolder.get().http().sendRequest(httpRequest,
                                RequestOptions.requestOptions().withResponseTimeout(3000L).withHttpMode(HttpMode.HTTP_1));
                        long responseTimeMs = System.currentTimeMillis() - start;
                        RepeaterStore.getInstance().add(result.request(),
                                result.hasResponse() ? result.response() : null,
                                responseTimeMs, RepeaterSource.MCP);

                        StringBuilder markdown = new StringBuilder();
                        markdown.append("### Request\n");
                        markdown.append(MarkdownFormatter.formatRequest(result.request()));
                        if (result.hasResponse()) {
                            markdown.append("### Response\n");
                            markdown.append(MarkdownFormatter.formatResponse(result.response()));
                        } else {
                            markdown.append("## No response received\n");
                        }
                        return ToolSupport.success(markdown.toString());

                    } catch (IllegalArgumentException e) {
                        return ToolSupport.error("Invalid parameter: " + e.getMessage());
                    } catch (Exception e) {
                        log.error("Unexpected error processing send_raw_request", e);
                        return ToolSupport.error("Unexpected error: " + e.getMessage());
                    }
                })
                .build();
    }

    public static McpServerFeatures.SyncToolSpecification sendRawHttp2Request() throws IOException {
        final String schema = FileHelper.readResourceAsString("schema/send_raw_http2_request.json");

        McpSchema.Tool tool =
                McpSchema.Tool.builder()
                        .name("send_raw_http2_request")
                        .title("Send Raw HTTP/2 Request")
                        .description("Send an HTTP/2 request to a specified host and port using structured headers and an optional body. " +
                                "Headers must include HTTP/2 pseudo-headers: :method, :path, :scheme, :authority.")
                        .inputSchema(McpJsonDefaults.getMapper(), schema)
                        .build();

        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(tool)
                .callHandler((exchange, request) -> {
                    Map<String, Object> arguments = request.arguments();

                    @SuppressWarnings("unchecked")
                    Map<String, Object> serviceMap = (Map<String, Object>) arguments.get("httpService");
                    if (serviceMap == null) {
                        return ToolSupport.error("Missing required parameter 'httpService'");
                    }

                    Object hostObj = serviceMap.get("host");
                    Object portObj = serviceMap.get("port");
                    if (hostObj == null || hostObj.toString().isBlank()) {
                        return ToolSupport.error("Missing required field 'httpService.host'");
                    }
                    if (portObj == null) {
                        return ToolSupport.error("Missing required field 'httpService.port'");
                    }

                    String host = hostObj.toString();
                    int port = ((Number) portObj).intValue();
                    boolean secure = !serviceMap.containsKey("secure")
                            || Boolean.TRUE.equals(serviceMap.get("secure"));

                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> headersList =
                            (List<Map<String, Object>>) arguments.get("headers");
                    if (headersList == null || headersList.isEmpty()) {
                        return ToolSupport.error("Missing required parameter 'headers'");
                    }

                    String body = arguments.containsKey("body")
                            ? arguments.get("body").toString() : "";

                    // Validate required HTTP/2 pseudo-headers
                    java.util.Set<String> presentNames = headersList.stream()
                            .map(h -> h.get("name").toString())
                            .collect(java.util.stream.Collectors.toSet());
                    List<String> required = List.of(":method", ":path", ":scheme", ":authority");
                    List<String> missing = required.stream()
                            .filter(p -> !presentNames.contains(p))
                            .toList();
                    if (!missing.isEmpty()) {
                        return ToolSupport.error(
                                "Missing required HTTP/2 pseudo-headers: " + String.join(", ", missing));
                    }

                    try {
                        // Sort: pseudo-headers first in Burp Suite canonical order, then regular headers
                        List<String> pseudoOrder = List.of(":scheme", ":method", ":path", ":authority");
                        List<HttpHeader> headers = headersList.stream()
                                .sorted(java.util.Comparator.comparingInt(h -> {
                                    int idx = pseudoOrder.indexOf(h.get("name").toString());
                                    return idx == -1 ? pseudoOrder.size() : idx;
                                }))
                                .map(h -> HttpHeader.httpHeader(
                                        h.get("name").toString().toLowerCase(),
                                        h.get("value").toString()))
                                .collect(java.util.stream.Collectors.toList());

                        HttpService httpService = HttpService.httpService(host, port, secure);
                        HttpRequest httpRequest = withDefaultHeaders(
                                HttpRequest.http2Request(httpService, headers, body));

                        long start = System.currentTimeMillis();
                        HttpRequestResponse result = ApiHolder.get().http().sendRequest(httpRequest,
                                RequestOptions.requestOptions()
                                        .withResponseTimeout(3000L)
                                        .withHttpMode(HttpMode.HTTP_2));
                        long responseTimeMs = System.currentTimeMillis() - start;
                        RepeaterStore.getInstance().add(result.request(),
                                result.hasResponse() ? result.response() : null,
                                responseTimeMs, RepeaterSource.MCP);

                        StringBuilder markdown = new StringBuilder();
                        markdown.append("### Request\n");
                        markdown.append(MarkdownFormatter.formatRequest(result.request()));
                        if (result.hasResponse()) {
                            markdown.append("### Response\n");
                            markdown.append(MarkdownFormatter.formatResponse(result.response()));
                        } else {
                            markdown.append("## No response received\n");
                        }
                        return ToolSupport.success(markdown.toString());

                    } catch (IllegalArgumentException e) {
                        return ToolSupport.error("Invalid parameter: " + e.getMessage());
                    } catch (Exception e) {
                        log.error("Unexpected error processing send_raw_http2_request", e);
                        return ToolSupport.error("Unexpected error: " + e.getMessage());
                    }
                })
                .build();
    }

    public static McpServerFeatures.SyncToolSpecification searchRepeater() throws IOException {
        final String schema = FileHelper.readResourceAsString("schema/search_repeater.json");

        McpSchema.Tool tool =
                McpSchema.Tool.builder()
                        .name("search_repeater")
                        .title("Search MCP Repeater history")
                        .description("Search MCP Repeater history for a Java regex pattern. " +
                                "Returns a flat paginated list of hits with surrounding context. " +
                                "Each hit includes item metadata (id, method, url, status, notes) " +
                                "and the matched text with context_chars characters before/after. " +
                                "Use offset/limit to paginate through results.")
                        .inputSchema(McpJsonDefaults.getMapper(), schema)
                        .build();

        return McpServerFeatures.SyncToolSpecification.builder()
                .tool(tool)
                .callHandler((exchange, request) -> {
                    Map<String, Object> args = request.arguments();

                    // Required: pattern
                    Object patternObj = args.get("pattern");
                    if (patternObj == null || patternObj.toString().isBlank()) {
                        return ToolSupport.error("Missing required parameter 'pattern'");
                    }
                    String pattern = patternObj.toString();

                    // Optional: context_chars (default 100, max 500)
                    int contextChars = 100;
                    if (args.containsKey("context_chars")) {
                        contextChars = Math.min(500, Math.max(0,
                                ((Number) args.get("context_chars")).intValue()));
                    }

                    // Optional: offset (default 0)
                    int offset = 0;
                    if (args.containsKey("offset")) {
                        offset = Math.max(0, ((Number) args.get("offset")).intValue());
                    }

                    // Optional: limit (default 10, clamped to [1,50])
                    int limit = 10;
                    if (args.containsKey("limit")) {
                        limit = Math.min(50, Math.max(1,
                                ((Number) args.get("limit")).intValue()));
                    }

                    // Get entries — snapshot from store, optionally filtered by id
                    List<burp.repeater.RepeaterEntry> snapshot = RepeaterStore.getInstance().getAll();
                    List<burp.repeater.RepeaterEntry> entries;
                    if (args.containsKey("id")) {
                        int targetId = ((Number) args.get("id")).intValue();
                        entries = snapshot.stream()
                                .filter(e -> e.id() == targetId)
                                .toList();
                        if (entries.isEmpty()) {
                            return ToolSupport.error(
                                    "No repeater entry found with ID: " + targetId +
                                    " (may have been evicted from history)");
                        }
                    } else {
                        entries = snapshot;
                    }

                    try {
                        String json = RepeaterSearcher.search(
                                entries, pattern, contextChars, offset, limit);
                        return ToolSupport.success(json);
                    } catch (java.util.regex.PatternSyntaxException e) {
                        return ToolSupport.error("Invalid regex pattern: " + e.getMessage());
                    } catch (Exception e) {
                        log.error("Unexpected error in search_repeater", e);
                        return ToolSupport.error("Unexpected error: " + e.getMessage());
                    }
                })
                .build();
    }

    private static HttpRequest withDefaultHeaders(HttpRequest request) {
        Map<String, String> defaults = new java.util.LinkedHashMap<>();
        defaults.put("User-Agent",       "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Safari/537.36");
        defaults.put("Accept",           "*/*");
        defaults.put("Accept-Language",  "en-US;q=0.9,en;q=0.8");
        defaults.put("Accept-Encoding",  "gzip, deflate, br");

        for (Map.Entry<String, String> entry : defaults.entrySet()) {
            if (!request.hasHeader(entry.getKey())) {
                request = request.withHeader(entry.getKey(), entry.getValue());
            }
        }
        return request;
    }
}