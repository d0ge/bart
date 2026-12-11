package burp.issues;

import javax.swing.table.AbstractTableModel;
import java.util.ArrayList;
import java.util.List;

public class IssueTableModel extends AbstractTableModel {


    private List<Issue> filtered = new ArrayList<>();

    public IssueTableModel() {}

    public void applyFilter(String text) {
        List<Issue> all = IssueStore.getInstance().getAll();
        if (text == null || text.isBlank()) {
            filtered = new ArrayList<>(all);
        } else {
            String lower = text.toLowerCase();
            filtered = new ArrayList<>();
            for (Issue issue : all) {
                if (matchesFilter(issue, lower)) {
                    filtered.add(issue);
                }
            }
        }
        fireTableDataChanged();
    }

    private boolean matchesFilter(Issue issue, String lower) {
        return String.valueOf(issue.id()).contains(lower)
                || (issue.name() != null && issue.name().toLowerCase().contains(lower))
                || (issue.severity() != null && issue.severity().name().toLowerCase().contains(lower))
                || (issue.confidence() != null && issue.confidence().name().toLowerCase().contains(lower))
                || (issue.host() != null && issue.host().toLowerCase().contains(lower))
                || (issue.path() != null && issue.path().toLowerCase().contains(lower));
    }

    public Issue getIssueAt(int row) {
        if (row < 0 || row >= filtered.size()) return null;
        return filtered.get(row);
    }

    @Override
    public int getRowCount() {
        return filtered.size();
    }

    @Override
    public int getColumnCount() {
        return IssueTableColumns.count();
    }

    @Override
    public String getColumnName(int column) {
        return IssueTableColumns.headerWithIndex(column);
    }

    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        Issue issue = filtered.get(rowIndex);
        return switch (columnIndex) {
            case 0 -> issue.id();
            case 1 -> issue.name();
            case 2 -> issue.severity() != null ? issue.severity().name() : "";
            case 3 -> issue.confidence() != null ? issue.confidence().name() : "";
            case 4 -> issue.host();
            case 5 -> issue.path();
            default -> "";
        };
    }

    @Override
    public Class<?> getColumnClass(int columnIndex) {
        return IssueTableColumns.typeForIndex(columnIndex);
    }

    @Override
    public boolean isCellEditable(int rowIndex, int columnIndex) {
        return false;
    }
}
