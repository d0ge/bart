package burp.issues;

import burp.api.montoya.scanner.audit.issues.AuditIssueSeverity;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;

public class IssueDetailPanel extends JPanel {

    private final JLabel severityIcon = new JLabel();
    private final JLabel nameLabel = new JLabel();
    private final JLabel severityValue = new JLabel();
    private final JLabel confidenceValue = new JLabel();
    private final JLabel urlValue = new JLabel();
    private final JEditorPane detailsPane = createDetailsPane();

    public IssueDetailPanel() {
        setLayout(new BorderLayout());

        // ── Top panel: title + meta (fixed, no scroll) ──────────────────────
        JPanel topPanel = new JPanel();
        topPanel.setLayout(new BoxLayout(topPanel, BoxLayout.Y_AXIS));
        topPanel.setBorder(new EmptyBorder(10, 0, 10, 12));

        // Header: icon + bold issue name
        JPanel header = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        header.setOpaque(false);
        header.setAlignmentX(Component.LEFT_ALIGNMENT);
        header.setBorder(new EmptyBorder(10, 0, 10, 0));
        Font base = nameLabel.getFont();
        nameLabel.setFont(base.deriveFont(Font.BOLD, base.getSize() * 1.5f));
        header.add(severityIcon);
        header.add(nameLabel);
        topPanel.add(header);

        topPanel.add(separator());

        // Meta info block
        JPanel meta = new JPanel();
        meta.setLayout(new BoxLayout(meta, BoxLayout.Y_AXIS));
        meta.setOpaque(false);
        meta.setAlignmentX(Component.LEFT_ALIGNMENT);
        meta.add(metaRow("Severity:", severityValue));
        meta.add(metaRow("Confidence:", confidenceValue));
        meta.add(metaRow("URL:", urlValue));
        topPanel.add(meta);

        topPanel.add(separator());

        // ── Center: HTML details pane fills remaining space ──────────────────
        JScrollPane scrollPane = new JScrollPane(detailsPane);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.getViewport().setBorder(null);
        // small padding inside the scroll area
        detailsPane.setBorder(new EmptyBorder(10, 10, 10, 12));

        add(topPanel, BorderLayout.NORTH);
        add(scrollPane, BorderLayout.CENTER);
    }

    public void display(Issue issue) {
        AuditIssueSeverity sev = issue.severity();
        severityIcon.setIcon(severityIcon(sev));
        severityIcon.setText(null);
        nameLabel.setText(issue.name() != null ? issue.name() : "");

        severityValue.setText(sev != null ? sev.name() : "");
        confidenceValue.setText(issue.confidence() != null ? issue.confidence().name() : "");
        String host = issue.host() != null ? issue.host() : "";
        String path = issue.path() != null ? issue.path() : "";
        urlValue.setText(host + path);

        detailsPane.setText(buildHtml(issue));
        detailsPane.setCaretPosition(0);
    }

    public void clear() {
        severityIcon.setIcon(null);
        nameLabel.setText("");
        severityValue.setText("");
        confidenceValue.setText("");
        urlValue.setText("");
        detailsPane.setText("");
    }

    private static JEditorPane createDetailsPane() {
        JEditorPane pane = new JEditorPane("text/html", "");
        pane.setEditable(false);
        pane.setOpaque(false);
        pane.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, true);
        return pane;
    }

    private static JSeparator separator() {
        JSeparator sep = new JSeparator(SwingConstants.HORIZONTAL);
        sep.setAlignmentX(Component.LEFT_ALIGNMENT);
        sep.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        sep.setBorder(new EmptyBorder(4, 0, 4, 0));
        return sep;
    }

    private static JPanel metaRow(String label, JLabel value) {
        JPanel row = new JPanel(new BorderLayout(6, 0));
        row.setOpaque(false);
        row.setBorder(new EmptyBorder(2, 10, 2, 0));
        JLabel lbl = new JLabel(label);
        lbl.setFont(lbl.getFont().deriveFont(Font.BOLD));
        lbl.setPreferredSize(new Dimension(120, 18));
        row.add(lbl, BorderLayout.WEST);
        row.add(value, BorderLayout.CENTER);
        return row;
    }

    private static Icon severityIcon(AuditIssueSeverity sev) {
        if (sev == null) return UIManager.getIcon("OptionPane.informationIcon");
        return switch (sev) {
            case HIGH           -> UIManager.getIcon("OptionPane.errorIcon");
            case MEDIUM         -> UIManager.getIcon("OptionPane.warningIcon");
            case LOW            -> UIManager.getIcon("OptionPane.informationIcon");
            case INFORMATION    -> UIManager.getIcon("OptionPane.informationIcon");
            case FALSE_POSITIVE -> UIManager.getIcon("OptionPane.questionIcon");
        };
    }

    private static String buildHtml(Issue issue) {
        StringBuilder sb = new StringBuilder();
        sb.append("<html><body style='font-family:sans-serif;font-size:12px;margin:4px;'>");

        appendSection(sb, "Description",           issue.description());
        appendSection(sb, "Detail",                issue.detail());
        appendSection(sb, "Background",            issue.background());
        appendSection(sb, "Remediation",           issue.remediation());
        appendSection(sb, "Remediation Background",issue.remediationBackground());

        if (issue.references() != null && !issue.references().isEmpty()) {
            sb.append("<p style='margin-top:8px;margin-bottom:2px;font-weight:bold;'>References</p><ul style='margin:0;padding-left:18px;'>");
            for (String ref : issue.references()) {
                sb.append("<li>").append(escape(ref)).append("</li>");
            }
            sb.append("</ul>");
        }

        sb.append("</body></html>");
        return sb.toString();
    }

    private static void appendSection(StringBuilder sb, String title, String value) {
        if (value == null || value.isBlank()) return;
        sb.append("<p style='margin-top:8px;margin-bottom:2px;font-weight:bold;'>")
          .append(escape(title))
          .append("</p><p style='margin:0;'>")
          .append(escape(value))
          .append("</p>");
    }

    private static String escape(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}