package burp.bart;

public class ClaudeResult {
    public final String output;
    public final String signal;
    public final String error;

    public ClaudeResult(String output, String signal, String error) {
        this.output = output != null ? output : "";
        this.signal = signal;
        this.error = error;
    }
}
