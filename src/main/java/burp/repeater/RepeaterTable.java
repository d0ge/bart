package burp.repeater;

import javax.swing.*;
import javax.swing.table.TableCellRenderer;
import java.awt.*;

class RepeaterTable extends JTable {

    private static final Color MCP_BG = new Color(173, 210, 240);
    private static final Color MCP_BG_SELECTED = new Color(100, 160, 210);

    private final RepeaterTableModel tableModel;

    RepeaterTable(RepeaterTableModel tableModel) {
        super(tableModel);
        this.tableModel = tableModel;
    }

    @Override
    public Component prepareRenderer(TableCellRenderer renderer, int row, int column) {
        Component c = super.prepareRenderer(renderer, row, column);
        int modelRow = convertRowIndexToModel(row);
        RepeaterEntry entry = tableModel.getEntryAt(modelRow);
        if (entry != null && entry.source() == RepeaterSource.MCP) {
            c.setBackground(isCellSelected(row, column) ? MCP_BG_SELECTED : MCP_BG);
            c.setForeground(Color.BLACK);
        } else if (!isCellSelected(row, column)) {
            c.setBackground(getBackground());
            c.setForeground(getForeground());
        }
        return c;
    }
}
