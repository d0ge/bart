package burp.mcp.helpers;

import burp.repeater.RepeaterEntry;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

public final class RepeaterSearcher {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private RepeaterSearcher() {}

    /**
     * Searches repeater entries for a regex pattern and returns paginated JSON.
     *
     * @param entries      list of entries to search (pre-filtered by caller)
     * @param pattern      Java regex pattern string
     * @param contextChars characters of context before/after each match
     * @param offset       number of hits to skip
     * @param limit        max hits to return (caller must clamp to [1,50])
     * @return JSON string with total, offset, limit, hits
     * @throws PatternSyntaxException if pattern is invalid
     * @implNote All hits are collected into memory before pagination is applied.
     *           Broad patterns (e.g. ".") against a full store (up to 65,536 entries)
     *           may produce a very large hit list. Pagination does not reduce memory
     *           pressure during the search phase.
     */
    public static String search(
            List<RepeaterEntry> entries,
            String pattern,
            int contextChars,
            int offset,
            int limit
    ) throws PatternSyntaxException {

        Pattern compiled = Pattern.compile(pattern);

        List<Hit> allHits = new ArrayList<>();
        for (RepeaterEntry entry : entries) {
            // HttpMessage.toString() returns the full raw HTTP wire text (request/status line + headers + body).
            // This is documented in the Montoya API: HttpMessage.toString() "Message as a String."
            collectHits(allHits, entry, entry.request().toString(), "request", compiled);
            if (entry.response() != null) {
                collectHits(allHits, entry, entry.response().toString(), "response", compiled);
            }
        }

        int total = allHits.size();

        List<Hit> page = List.of();
        if (offset < total) {
            int end = Math.min(offset + limit, total);
            page = allHits.subList(offset, end);
        }

        ObjectNode root = MAPPER.createObjectNode();
        root.put("total", total);
        root.put("offset", offset);
        root.put("limit", limit);

        ArrayNode hitsNode = root.putArray("hits");
        for (Hit hit : page) {
            ObjectNode hitNode = hitsNode.addObject();
            hitNode.put("item_id", hit.entry.id());
            hitNode.put("part", hit.part);
            hitNode.put("char_offset", hit.charOffset);
            hitNode.put("context", extractContext(hit.text, hit.charOffset, hit.matchEnd, contextChars));
        }

        try {
            return MAPPER.writeValueAsString(root);
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize search results", e);
        }
    }

    private static void collectHits(
            List<Hit> hits,
            RepeaterEntry entry,
            String text,
            String part,
            Pattern pattern
    ) {
        Matcher matcher = pattern.matcher(text);
        while (matcher.find()) {
            hits.add(new Hit(entry, part, text, matcher.start(), matcher.end()));
        }
    }

    private static String extractContext(String s, int start, int end, int contextChars) {
        int ctxStart = Math.max(0, start - contextChars);
        int ctxEnd = Math.min(s.length(), end + contextChars);
        String prefix = ctxStart > 0 ? "..." : "";
        String suffix = ctxEnd < s.length() ? "..." : "";
        return prefix
                + s.substring(ctxStart, start)
                + ">>> " + s.substring(start, end) + " <<<"
                + s.substring(end, ctxEnd)
                + suffix;
    }

    private record Hit(RepeaterEntry entry, String part, String text, int charOffset, int matchEnd) {}
}
