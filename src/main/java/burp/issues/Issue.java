package burp.issues;

import burp.api.montoya.http.message.requests.HttpRequest;
import burp.api.montoya.http.message.responses.HttpResponse;
import burp.api.montoya.scanner.audit.issues.AuditIssueConfidence;
import burp.api.montoya.scanner.audit.issues.AuditIssueSeverity;

import java.util.List;

public class Issue {

    private final int id;
    private final String name;
    private final String host;
    private final String path;
    private final AuditIssueSeverity severity;
    private final AuditIssueConfidence confidence;
    private final String description;
    private final String detail;
    private final String background;
    private final String remediation;
    private final String remediationBackground;
    private final List<String> references;
    private final HttpRequest request;
    private final HttpResponse response;

    private Issue(Builder builder) {
        this.id = builder.id;
        this.name = builder.name;
        this.host = builder.host;
        this.path = builder.path;
        this.severity = builder.severity;
        this.confidence = builder.confidence;
        this.description = builder.description;
        this.detail = builder.detail;
        this.background = builder.background;
        this.remediation = builder.remediation;
        this.remediationBackground = builder.remediationBackground;
        this.references = builder.references != null ? List.copyOf(builder.references) : List.of();
        this.request = builder.request;
        this.response = builder.response;
    }

    public int id() { return id; }
    public String name() { return name; }
    public String host() { return host; }
    public String path() { return path; }
    public AuditIssueSeverity severity() { return severity; }
    public AuditIssueConfidence confidence() { return confidence; }
    public String description() { return description; }
    public String detail() { return detail; }
    public String background() { return background; }
    public String remediation() { return remediation; }
    public String remediationBackground() { return remediationBackground; }
    public List<String> references() { return references; }
    public HttpRequest request() { return request; }
    public HttpResponse response() { return response; }

    public Issue withId(int id) {
        return new Builder(this).id(id).build();
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private int id;
        private String name;
        private String host;
        private String path;
        private AuditIssueSeverity severity;
        private AuditIssueConfidence confidence;
        private String description;
        private String detail;
        private String background;
        private String remediation;
        private String remediationBackground;
        private List<String> references;
        private HttpRequest request;
        private HttpResponse response;

        public Builder() {}

        private Builder(Issue issue) {
            this.id = issue.id;
            this.name = issue.name;
            this.host = issue.host;
            this.path = issue.path;
            this.severity = issue.severity;
            this.confidence = issue.confidence;
            this.description = issue.description;
            this.detail = issue.detail;
            this.background = issue.background;
            this.remediation = issue.remediation;
            this.remediationBackground = issue.remediationBackground;
            this.references = issue.references;
            this.request = issue.request;
            this.response = issue.response;
        }

        public Builder id(int id) { this.id = id; return this; }
        public Builder name(String name) { this.name = name; return this; }
        public Builder host(String host) { this.host = host; return this; }
        public Builder path(String path) { this.path = path; return this; }
        public Builder severity(AuditIssueSeverity severity) { this.severity = severity; return this; }
        public Builder confidence(AuditIssueConfidence confidence) { this.confidence = confidence; return this; }
        public Builder description(String description) { this.description = description; return this; }
        public Builder detail(String detail) { this.detail = detail; return this; }
        public Builder background(String background) { this.background = background; return this; }
        public Builder remediation(String remediation) { this.remediation = remediation; return this; }
        public Builder remediationBackground(String remediationBackground) { this.remediationBackground = remediationBackground; return this; }
        public Builder references(List<String> references) { this.references = references; return this; }
        public Builder request(HttpRequest request) { this.request = request; return this; }
        public Builder response(HttpResponse response) { this.response = response; return this; }

        public Issue build() { return new Issue(this); }
    }
}
