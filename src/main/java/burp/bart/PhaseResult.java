package burp.bart;

public class PhaseResult {
    public final boolean success;
    public final String output;
    public final String reason;

    public PhaseResult(boolean success, String output, String reason) {
        this.success = success;
        this.output = output != null ? output : "";
        this.reason = reason != null ? reason : "";
    }
}
