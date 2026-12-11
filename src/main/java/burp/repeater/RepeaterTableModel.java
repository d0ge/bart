package burp.repeater;

import javax.swing.table.AbstractTableModel;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Set;

public class RepeaterTableModel extends AbstractTableModel {

    private List<RepeaterEntry> filtered = new ArrayList<>();

    public RepeaterTableModel() {}

    public void applyFilter(String text, Set<RepeaterSource> allowedSources) {
        List<RepeaterEntry> all = RepeaterStore.getInstance().getAll();
        String lower = (text == null || text.isBlank()) ? null : text.toLowerCase();
        filtered = new ArrayList<>();
        for (RepeaterEntry entry : all) {
            if (!allowedSources.contains(entry.source())) continue;
            if (lower == null || matchesFilter(entry, lower)) {
                filtered.add(entry);
            }
        }
        fireTableDataChanged();
    }

    private boolean matchesFilter(RepeaterEntry entry, String lower) {
        String method = entry.request() != null ? entry.request().method() : "";
        String url = entry.request() != null ? entry.request().url() : "";
        return String.valueOf(entry.id()).contains(lower)
                || (method != null && method.toLowerCase().contains(lower))
                || (url != null && url.toLowerCase().contains(lower))
                || String.valueOf(entry.statusCode()).contains(lower)
                || (entry.notes() != null && entry.notes().toLowerCase().contains(lower));
    }

    public RepeaterEntry getEntryAt(int row) {
        if (row < 0 || row >= filtered.size()) return null;
        return filtered.get(row);
    }

    @Override
    public int getRowCount() {
        return filtered.size();
    }

    @Override
    public int getColumnCount() {
        return RepeaterTableColumns.count();
    }

    @Override
    public String getColumnName(int column) {
        return RepeaterTableColumns.headerWithIndex(column);
    }

    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        RepeaterEntry entry = filtered.get(rowIndex);
        return switch (columnIndex) {
            case 0 -> entry.id();
            case 1 -> entry.source().name();
            case 2 -> entry.request() != null ? entry.request().method() : "";
            case 3 -> entry.request() != null ? entry.request().url() : "";
            case 4 -> entry.statusCode();
            case 5 -> entry.length();
            case 6 -> entry.contentLength();
            case 7 -> entry.responseTimeMs();
            case 8 -> entry.notes();
            case 9 -> new SimpleDateFormat("HH:mm:ss").format(new Date(entry.timestamp()));
            default -> "";
        };
    }

    @Override
    public Class<?> getColumnClass(int columnIndex) {
        return RepeaterTableColumns.typeForIndex(columnIndex);
    }

    @Override
    public boolean isCellEditable(int rowIndex, int columnIndex) {
        return columnIndex == 8;
    }

    @Override
    public void setValueAt(Object value, int rowIndex, int columnIndex) {
        if (columnIndex != 8) return;
        RepeaterEntry entry = getEntryAt(rowIndex);
        if (entry == null) return;
        RepeaterStore.getInstance().updateNotes(entry.id(), value.toString());
    }
}
