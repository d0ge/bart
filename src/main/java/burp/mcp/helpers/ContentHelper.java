package burp.mcp.helpers;

import burp.api.montoya.http.message.MimeType;

public class ContentHelper {

    private static final int DEFAULT_MAX_LENGTH = 1000;
    private static final int JSON_MAX_LENGTH = 1000;
    private static final int XML_MAX_LENGTH = 1000;

    /**
     * HTML tags that should be completely removed including their content.
     * Add new tags here to exclude them from text extraction.
     */
    private static final String[] HTML_TAGS_TO_EXCLUDE = {
            "style",      // CSS styling
            "script",     // JavaScript code
            "noscript",   // Fallback content for non-JS browsers
            "iframe",     // Embedded frames
            "svg",        // SVG graphics code
            "canvas",     // Canvas graphics
            "head",       // Document metadata
            "link",       // External resource links
            "meta"        // Metadata tags
    };

    /**
     * Truncates content based on MIME type with smart handling.
     *
     * @param content       The content to truncate
     * @param mimeType      The MIME type of the content
     * @param contentLength The original content length in bytes
     * @return Truncated or metadata string
     */
    public static String truncateContent(String content, MimeType mimeType, long contentLength) {
        if (content == null || content.isEmpty()) {
            return "";
        }

        // Binary content - show metadata only
        if (isContentBinary(mimeType)) {
            return formatBinaryMetadata(mimeType, contentLength);
        }

        // HTML - extract text only
        if (mimeType == MimeType.HTML) {
            String extractedText = extractTextFromHtml(content);
            return truncateText(extractedText, DEFAULT_MAX_LENGTH);
        }

        // JSON - smart truncation
        if (mimeType == MimeType.JSON) {
            if (content.length() <= JSON_MAX_LENGTH) {
                return content;
            }
            // Try to find a good truncation point (end of object/array)
            int truncateAt = findJsonTruncationPoint(content, JSON_MAX_LENGTH);
            return content.substring(0, truncateAt) + "\n... [truncated, showing " + truncateAt + " of " + content.length() + " bytes]";
        }

        // XML - simple truncation
        if (mimeType == MimeType.XML) {
            if (content.length() <= XML_MAX_LENGTH) {
                return content;
            }
            return content.substring(0, DEFAULT_MAX_LENGTH) + "\n... [truncated, showing " + DEFAULT_MAX_LENGTH + " of " + content.length() + " bytes]";
        }

        // Plain text or unrecognized
        if (mimeType == MimeType.PLAIN_TEXT || mimeType == MimeType.UNRECOGNIZED || mimeType == MimeType.NONE) {
            // For unrecognized, check if it's printable ASCII
            if (mimeType == MimeType.UNRECOGNIZED && !isPrintableAscii(content.substring(0, Math.min(1000, content.length())))) {
                return formatBinaryMetadata(mimeType, contentLength);
            }
            return truncateText(content, DEFAULT_MAX_LENGTH);
        }

        // Default: treat as text
        return truncateText(content, DEFAULT_MAX_LENGTH);
    }

    /**
     * Checks if the content type is binary.
     *
     * @param mimeType The MIME type to check
     * @return true if binary, false otherwise
     */
    public static boolean isContentBinary(MimeType mimeType) {
        return mimeType == MimeType.IMAGE_UNKNOWN ||
                mimeType == MimeType.IMAGE_JPEG ||
                mimeType == MimeType.IMAGE_GIF ||
                mimeType == MimeType.IMAGE_PNG ||
                mimeType == MimeType.IMAGE_BMP ||
                mimeType == MimeType.IMAGE_TIFF ||
                mimeType == MimeType.IMAGE_SVG_XML ||
                mimeType == MimeType.SOUND ||
                mimeType == MimeType.VIDEO ||
                mimeType == MimeType.APPLICATION_FLASH ||
                mimeType == MimeType.APPLICATION_UNKNOWN ||
                mimeType == MimeType.FONT_WOFF ||
                mimeType == MimeType.FONT_WOFF2 ||
                mimeType == MimeType.CSS ||
                mimeType == MimeType.SCRIPT ||
                mimeType == MimeType.LEGACY_SER_AMF;
    }

    /**
     * Extracts text content from HTML by stripping tags.
     * Removes specified tags entirely (including their content), then removes all other tags.
     *
     * @param html The HTML content
     * @return Plain text extracted from HTML
     */
    public static String extractTextFromHtml(String html) {
        String text = html;

        // First, remove all excluded tags entirely (including their content)
        // Use case-insensitive matching and DOTALL flag to handle multiline content
        // Pattern explanation: (?si) = case-insensitive + dotall, <tag[^>]*> = opening tag with attributes, .*? = content (non-greedy), </tag> = closing tag
        for (String tag : HTML_TAGS_TO_EXCLUDE) {
            text = text.replaceAll("(?si)<" + tag + "[^>]*>.*?</" + tag + ">", "\n");
        }

        // Also remove HTML comments
        text = text.replaceAll("(?s)<!--.*?-->", " ");

        // Then remove all remaining HTML tags (opening and closing)
        text = text.replaceAll("<[^>]*>", " ");

        // Clean up excessive whitespace (collapse multiple spaces into single)
        text = text.replaceAll("\\s+", " ");

        // Clean up excessive whitespace (collapse multiple newlines into single)
        text = text.replaceAll("\\n+", "\n");

        return text.trim();
    }

    /**
     * Checks if the content is printable ASCII.
     *
     * @param content The content to check
     * @return true if mostly printable ASCII, false otherwise
     */
    public static boolean isPrintableAscii(String content) {
        if (content == null || content.isEmpty()) {
            return true;
        }

        int printableCount = 0;
        int totalCount = Math.min(content.length(), 1000);

        for (int i = 0; i < totalCount; i++) {
            char c = content.charAt(i);
            // Printable ASCII range (space to tilde) plus common whitespace
            if ((c >= 32 && c <= 126) || c == '\n' || c == '\r' || c == '\t') {
                printableCount++;
            }
        }

        // Consider printable if at least 90% is printable ASCII
        return (printableCount * 100.0 / totalCount) >= 90.0;
    }

    /**
     * Formats binary content metadata.
     *
     * @param mimeType      The MIME type
     * @param contentLength The content length in bytes
     * @return Formatted metadata string
     */
    public static String formatBinaryMetadata(MimeType mimeType, long contentLength) {
        return "[Binary data: " + mimeType.description() + ", " + contentLength + " bytes]";
    }

    /**
     * Truncates text content with indicator.
     *
     * @param text      The text to truncate
     * @param maxLength The maximum length
     * @return Truncated text with indicator if needed
     */
    private static String truncateText(String text, int maxLength) {
        if (text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength) + "\n... [truncated, showing " + maxLength + " of " + text.length() + " bytes]";
    }

    /**
     * Finds a good truncation point for JSON content.
     * Tries to end at a complete object or array.
     *
     * @param json      The JSON content
     * @param maxLength The maximum length
     * @return The index to truncate at
     */
    private static int findJsonTruncationPoint(String json, int maxLength) {
        // Look backwards from maxLength to find closing brace/bracket
        int searchStart = Math.min(maxLength, json.length());

        for (int i = searchStart - 1; i >= Math.max(0, searchStart - 200); i--) {
            char c = json.charAt(i);
            if (c == '}' || c == ']') {
                return i + 1;
            }
        }

        // If no good point found, just truncate at maxLength
        return Math.min(maxLength, json.length());
    }
}
