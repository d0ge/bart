package burp.mcp.adapters;

import burp.api.montoya.http.message.HttpRequestResponse;
import burp.issues.Issue;
import burp.issues.IssueStore;
import burp.mcp.helpers.MarkdownFormatter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Adapter for retrieving and formatting custom issues from the IssueStore.
 * Enables send_request and other tools to use "issues" as a data source.
 */
public class IssueAdapter implements DataSourceAdapter<Issue, Map<String, Object>> {

    private static final Logger log = LoggerFactory.getLogger(IssueAdapter.class);

    @Override
    public String getSourceName() {
        return "issues";
    }

    @Override
    public List<Issue> getItems(Map<String, Object> filterArgs) throws DataSourceException {
        try {
            List<Issue> issues = new ArrayList<>(IssueStore.getInstance().getAll());
            log.debug("Retrieved {} custom issues from store", issues.size());

            int from = 0;
            int to = issues.size();

            if (filterArgs.containsKey("from")) {
                from = (int) filterArgs.get("from");
            }
            if (filterArgs.containsKey("to")) {
                to = (int) filterArgs.get("to");
            }

            if (from < 0) {
                throw new DataSourceException("Parameter 'from' must be non-negative, got: " + from);
            }
            if (to < from) {
                throw new DataSourceException("Parameter 'to' must be >= 'from', got: from=" + from + ", to=" + to);
            }

            if (from > 0 || to < issues.size()) {
                int originalSize = issues.size();
                int finalTo = Math.min(to, originalSize);
                if (from < originalSize) {
                    issues = issues.subList(from, finalTo);
                    log.debug("Applied pagination: from={}, to={}, result size={}", from, finalTo, issues.size());
                } else {
                    issues = new ArrayList<>();
                    log.debug("From index {} is beyond list size {}, returning empty list", from, originalSize);
                }
            }

            return issues;

        } catch (DataSourceException e) {
            throw e;
        } catch (Exception e) {
            log.error("Error retrieving custom issues", e);
            throw new DataSourceException("Failed to retrieve custom issues: " + e.getMessage(), e);
        }
    }

    @Override
    public Map<String, Object> itemToMap(Issue issue) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", issue.id());
        map.put("name", issue.name());
        map.put("host", issue.host());
        map.put("path", issue.path());
        map.put("severity", issue.severity().toString());
        map.put("confidence", issue.confidence().toString());

        if (issue.description() != null && !issue.description().isEmpty()) {
            map.put("description", issue.description());
        }
        if (issue.detail() != null && !issue.detail().isEmpty()) {
            map.put("detail", issue.detail());
        }
        if (issue.background() != null && !issue.background().isEmpty()) {
            map.put("background", issue.background());
        }
        if (issue.remediation() != null && !issue.remediation().isEmpty()) {
            map.put("remediation", issue.remediation());
        }
        if (issue.remediationBackground() != null && !issue.remediationBackground().isEmpty()) {
            map.put("remediationBackground", issue.remediationBackground());
        }
        if (!issue.references().isEmpty()) {
            map.put("references", issue.references());
        }
        if (issue.request() != null) {
            map.put("request", MarkdownFormatter.formatRequest(issue.request()));
        }
        if (issue.response() != null) {
            map.put("response", MarkdownFormatter.formatResponse(issue.response()));
        }

        return map;
    }

    @Override
    public Issue getItemById(Object idObj) throws DataSourceException {
        if (idObj == null) {
            throw new DataSourceException("Issue ID cannot be null");
        }

        int id;
        try {
            id = idObj instanceof Number num ? num.intValue() : Integer.parseInt(idObj.toString().trim());
        } catch (NumberFormatException e) {
            throw new DataSourceException("Invalid issue ID '" + idObj + "': must be an integer");
        }

        return IssueStore.getInstance().getAll().stream()
                .filter(issue -> issue.id() == id)
                .findFirst()
                .orElseThrow(() -> new DataSourceException("Issue with ID " + id + " not found"));
    }

    @Override
    public HttpRequestResponse getRequestResponseById(Object idObj) throws DataSourceException {
        Issue issue = getItemById(idObj);
        if (issue.request() == null) {
            throw new DataSourceException("Issue with ID " + idObj + " has no associated request");
        }
        return HttpRequestResponse.httpRequestResponse(issue.request(), issue.response());
    }
}