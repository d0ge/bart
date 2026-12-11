package burp.repeater;

import burp.api.montoya.http.message.requests.HttpRequest;
import burp.api.montoya.http.message.responses.HttpResponse;

public final class RepeaterEntry {
    private final int id;
    private final HttpRequest request;
    private final HttpResponse response;
    private final int statusCode;
    private final int length;
    private final int contentLength;
    private final long responseTimeMs;
    private final String notes;
    private final long timestamp;
    private final RepeaterSource source;

    public RepeaterEntry(int id, HttpRequest request, HttpResponse response,
                         int statusCode, int length, int contentLength, long responseTimeMs,
                         String notes, long timestamp, RepeaterSource source) {
        this.id = id;
        this.request = request;
        this.response = response;
        this.statusCode = statusCode;
        this.length = length;
        this.contentLength = contentLength;
        this.responseTimeMs = responseTimeMs;
        this.notes = notes;
        this.timestamp = timestamp;
        this.source = source;
    }

    public int id() { return id; }
    public HttpRequest request() { return request; }
    public HttpResponse response() { return response; }
    public int statusCode() { return statusCode; }
    public int length() { return length; }
    public int contentLength() { return contentLength; }
    public long responseTimeMs() { return responseTimeMs; }
    public String notes() { return notes; }
    public long timestamp() { return timestamp; }
    public RepeaterSource source() { return source; }

    public RepeaterEntry withNotes(String notes) {
        return new RepeaterEntry(id, request, response, statusCode, length, contentLength, responseTimeMs, notes, timestamp, source);
    }
}
