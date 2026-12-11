package burp.issues;

import burp.api.montoya.core.Annotations;
import burp.api.montoya.http.message.HttpRequestResponse;
import burp.api.montoya.scanner.audit.issues.AuditIssueConfidence;
import burp.api.montoya.scanner.audit.issues.AuditIssueSeverity;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.ArrayList;
import java.util.List;

public class IssueSerializer {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private IssueSerializer() {}

    public static HttpRequestResponse toEntry(Issue issue) {
        try {
            ObjectNode node = MAPPER.createObjectNode();
            node.put("id", issue.id());
            node.put("name", issue.name());
            node.put("host", issue.host());
            node.put("path", issue.path());
            node.put("severity", issue.severity().name());
            node.put("confidence", issue.confidence().name());
            if (issue.description() != null) node.put("description", issue.description());
            if (issue.detail() != null) node.put("detail", issue.detail());
            if (issue.background() != null) node.put("background", issue.background());
            if (issue.remediation() != null) node.put("remediation", issue.remediation());
            if (issue.remediationBackground() != null) node.put("remediationBackground", issue.remediationBackground());

            ArrayNode refs = node.putArray("references");
            for (String ref : issue.references()) {
                refs.add(ref);
            }

            String json = MAPPER.writeValueAsString(node);
            Annotations annotations = Annotations.annotations(json);
            return HttpRequestResponse.httpRequestResponse(issue.request(), issue.response(), annotations);
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize issue to HttpRequestResponse", e);
        }
    }

    public static Issue fromEntry(HttpRequestResponse entry) {
        try {
            String notes = entry.annotations().notes();
            ObjectNode node = (ObjectNode) MAPPER.readTree(notes);

            Issue.Builder builder = Issue.builder()
                    .id(node.get("id").asInt())
                    .name(node.get("name").asText())
                    .host(node.get("host").asText())
                    .path(node.get("path").asText())
                    .severity(AuditIssueSeverity.valueOf(node.get("severity").asText()))
                    .confidence(AuditIssueConfidence.valueOf(node.get("confidence").asText()));

            if (node.has("description") && !node.get("description").isNull()) {
                builder.description(node.get("description").asText());
            }
            if (node.has("detail") && !node.get("detail").isNull()) {
                builder.detail(node.get("detail").asText());
            }
            if (node.has("background") && !node.get("background").isNull()) {
                builder.background(node.get("background").asText());
            }
            if (node.has("remediation") && !node.get("remediation").isNull()) {
                builder.remediation(node.get("remediation").asText());
            }
            if (node.has("remediationBackground") && !node.get("remediationBackground").isNull()) {
                builder.remediationBackground(node.get("remediationBackground").asText());
            }

            List<String> references = new ArrayList<>();
            if (node.has("references") && node.get("references").isArray()) {
                for (var ref : node.get("references")) {
                    references.add(ref.asText());
                }
            }
            builder.references(references);

            builder.request(entry.request());
            if (entry.hasResponse()) {
                builder.response(entry.response());
            }

            return builder.build();
        } catch (Exception e) {
            throw new RuntimeException("Failed to deserialize Issue from HttpRequestResponse", e);
        }
    }
}
