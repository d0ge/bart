package burp.mcp.helpers;

import burp.api.montoya.http.message.HttpHeader;
import burp.api.montoya.http.message.requests.HttpRequest;
import burp.api.montoya.http.message.responses.HttpResponse;

public class MarkdownFormatter {

    /**
     * HTTP headers that should be excluded from request/response output.
     * Header names are case-insensitive.
     */
    private static final String[] HTTP_HEADERS_TO_EXCLUDE = {
            "Content-Security-Policy",
            "Content-Security-Policy-Report-Only",
            "Strict-Transport-Security",
            "Permissions-Policy",
            "Feature-Policy",
            "Cache-Control",
            "Sec-Ch-Ua",
            "Sec-Ch-Ua-Mobile",
            "Sec-Ch-Ua-Platform",
            "Accept-Language",
            "User-Agent",
            "Accept",
            "Accept-Encoding",
            "Connection",
            "Sec-Fetch-Site",
            "Sec-Fetch-Mode",
            "Sec-Fetch-User",
            "Sec-Fetch-Dest",
            "Authorization"
    };


    /**
     * Formats an HttpRequest into markdown with HTTP-format code block.
     *
     * @param request The request to format
     * @return Markdown-formatted string for the request
     */
    public static String formatRequest(HttpRequest request) {
        StringBuilder markdown = new StringBuilder();

        try {
            // Request line
            markdown.append("```http").append("\n");
            markdown.append(request.method()).append(" ")
                    .append(request.path()).append(" ")
                    .append(request.httpVersion()).append("\n");

            // Headers (filter out excluded headers)
            for (HttpHeader header : request.headers()) {
                if (includeHeader(header.name())) {
                    markdown.append(header.name()).append(": ").append(header.value()).append("\n");
                }
            }

            // Blank line between headers and body
            markdown.append("\n");

            // Body
            String body = request.bodyToString();
            if (body != null && !body.isEmpty()) {
                if (body.length() > 1000) {
                    markdown.append(body, 0, 1000);
                    markdown.append("\n... [truncated, showing 1000 of ").append(body.length()).append(" bytes]");
                } else {
                    markdown.append(body);
                }
            }
            markdown.append("```").append("\n");
        } catch (Exception e) {
            markdown.append("[Error formatting request: ").append(e.getMessage()).append("]");
        }

        return markdown.toString();
    }

    /**
     * Formats an HttpResponse into markdown with HTTP-format code block.
     *
     * @param response The response to format
     * @return Markdown-formatted string for the response
     */
    public static String formatResponse(HttpResponse response) {
        StringBuilder markdown = new StringBuilder();

        try {
            // Status line
            markdown.append("```http").append("\n");
            markdown.append(response.httpVersion()).append(" ")
                    .append(response.statusCode()).append(" ")
                    .append(response.reasonPhrase()).append("\n");

            // Headers (filter out excluded headers)
            for (HttpHeader header : response.headers()) {
                if (includeHeader(header.name())) {
                    markdown.append(header.name()).append(": ").append(header.value()).append("\n");
                }
            }

            // Blank line between headers and body
            markdown.append("\n");

            // Body with smart truncation
            String body = response.bodyToString();
            if (body != null && !body.isEmpty()) {
                long contentLength = response.body().length();
                String truncatedBody = ContentHelper.truncateContent(
                        body,
                        response.mimeType(),
                        contentLength
                );
                markdown.append(truncatedBody);
            } else {
                markdown.append("\n");
            }
            markdown.append("```").append("\n");
        } catch (Exception e) {
            markdown.append("[Error formatting response: ").append(e.getMessage()).append("]");
        }

        return markdown.toString();
    }

    /**
     * Checks if a header should be excluded from output.
     * Uses case-insensitive comparison since HTTP headers are case-insensitive.
     *
     * @param headerName The header name to check
     * @return true if the header should be excluded, false otherwise
     */
    private static boolean includeHeader(String headerName) {
        if (headerName == null) {
            return false;
        }

        for (String excludedHeader : HTTP_HEADERS_TO_EXCLUDE) {
            if (headerName.equalsIgnoreCase(excludedHeader)) {
                return false;
            }
        }

        return true;
    }
}
