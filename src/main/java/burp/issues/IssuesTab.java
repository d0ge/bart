package burp.issues;

import burp.api.montoya.MontoyaApi;
import burp.api.montoya.ui.editor.EditorOptions;
import burp.api.montoya.ui.editor.HttpRequestEditor;
import burp.api.montoya.ui.editor.HttpResponseEditor;
import burp.repeater.RepeaterSource;
import burp.repeater.RepeaterStore;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

public class IssuesTab extends JPanel {

    private final IssueTableModel tableModel;
    private final HttpRequestEditor requestEditor;
    private final HttpResponseEditor responseEditor;
    private final IssueDetailPanel detailPanel;

    public IssuesTab(MontoyaApi api) {
        setLayout(new BorderLayout());

        tableModel = new IssueTableModel();
        tableModel.applyFilter("");

        requestEditor = api.userInterface().createHttpRequestEditor(EditorOptions.READ_ONLY);
        responseEditor = api.userInterface().createHttpResponseEditor(EditorOptions.READ_ONLY);
        detailPanel = new IssueDetailPanel();

        // Search box
        JTextField searchField = new JTextField(25);
        searchField.setToolTipText("Search issues...");
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { filter(); }
            @Override public void removeUpdate(DocumentEvent e) { filter(); }
            @Override public void changedUpdate(DocumentEvent e) { filter(); }
            private void filter() { tableModel.applyFilter(searchField.getText()); }
        });

        JPanel searchInner = new JPanel(new BorderLayout(4, 0));
        searchInner.add(new JLabel("Search: "), BorderLayout.WEST);
        searchInner.add(searchField, BorderLayout.CENTER);

        JPanel searchPanel = new JPanel(new BorderLayout());
        searchPanel.add(searchInner, BorderLayout.EAST);
        searchPanel.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));

        // Table
        JTable table = new JTable(tableModel);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        table.setRowSorter(new TableRowSorter<>(tableModel));

        ((DefaultTableCellRenderer) table.getTableHeader().getDefaultRenderer())
                .setHorizontalAlignment(SwingConstants.LEFT);

        // Bottom 3-column panel
        JSplitPane bottomSplit1 = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
                labeled("Request", requestEditor.uiComponent()),
                labeled("Response", responseEditor.uiComponent()));
        bottomSplit1.setResizeWeight(0.5);

        JSplitPane bottomSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
                bottomSplit1, labeled("Details", detailPanel));
        bottomSplit.setResizeWeight(0.75);

        // Main vertical split: table top, bottom panel below
        JScrollPane tableScroll = new JScrollPane(table);
        tableScroll.getViewport().addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                int total = tableScroll.getViewport().getWidth();
                int[] pct = IssueTableColumns.columnWidthPercentages();
                for (int i = 0; i < pct.length; i++) {
                    table.getColumnModel().getColumn(i).setPreferredWidth(total * pct[i] / 100);
                }
            }
        });
        JSplitPane mainSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableScroll, null);
        mainSplit.setResizeWeight(1.0);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            int row = table.getSelectedRow();
            if (row < 0) {
                detailPanel.clear();
                mainSplit.setBottomComponent(null);
                mainSplit.setResizeWeight(1.0);
                return;
            }
            int modelRow = table.convertRowIndexToModel(row);
            Issue issue = tableModel.getIssueAt(modelRow);
            if (issue == null) {
                detailPanel.clear();
                mainSplit.setBottomComponent(null);
                mainSplit.setResizeWeight(1.0);
                return;
            }
            if (issue.request() != null) {
                requestEditor.setRequest(issue.request());
            }
            if (issue.response() != null) {
                responseEditor.setResponse(issue.response());
            }
            detailPanel.display(issue);
            if (mainSplit.getBottomComponent() == null) {
                mainSplit.setBottomComponent(bottomSplit);
                mainSplit.setResizeWeight(0.4);
                mainSplit.setDividerLocation(0.4);
            }
        });

        // Context menu
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) { maybeShowPopup(e); }
            @Override
            public void mouseReleased(MouseEvent e) { maybeShowPopup(e); }

            private void maybeShowPopup(MouseEvent e) {
                if (!e.isPopupTrigger()) return;
                int row = table.rowAtPoint(e.getPoint());
                if (row >= 0) {
                    table.setRowSelectionInterval(row, row);
                }
                int modelRow = row >= 0 ? table.convertRowIndexToModel(row) : -1;
                Issue selectedIssue = modelRow >= 0 ? tableModel.getIssueAt(modelRow) : null;

                JPopupMenu menu = new JPopupMenu();

                JMenuItem deleteItem = new JMenuItem("Delete Issue");
                deleteItem.setEnabled(selectedIssue != null);
                deleteItem.addActionListener(ev -> {
                    if (selectedIssue != null) {
                        IssueStore.getInstance().delete(selectedIssue.id());
                        detailPanel.clear();
                        mainSplit.setBottomComponent(null);
                        mainSplit.setResizeWeight(1.0);
                    }
                });
                menu.add(deleteItem);

                JMenuItem sendToRepeaterItem = new JMenuItem("Send to MCP Repeater");
                sendToRepeaterItem.setEnabled(selectedIssue != null && selectedIssue.request() != null);
                sendToRepeaterItem.addActionListener(ev -> {
                    if (selectedIssue != null && selectedIssue.request() != null) {
                        RepeaterStore.getInstance().add(selectedIssue.request(), selectedIssue.response(), 0, RepeaterSource.MANUAL);
                    }
                });
                menu.add(sendToRepeaterItem);
                menu.addSeparator();

                JMenuItem deleteAllItem = new JMenuItem("Delete All");
                deleteAllItem.addActionListener(ev -> {
                    IssueStore.getInstance().deleteAll();
                    detailPanel.clear();
                    mainSplit.setBottomComponent(null);
                    mainSplit.setResizeWeight(1.0);
                });
                menu.add(deleteAllItem);

                menu.show(e.getComponent(), e.getX(), e.getY());
            }
        });

        add(searchPanel, BorderLayout.NORTH);
        add(mainSplit, BorderLayout.CENTER);

        // Refresh table when new issues are added
        IssueStore.getInstance().addChangeListener(() ->
                SwingUtilities.invokeLater(() -> tableModel.applyFilter(searchField.getText()))
        );

        api.userInterface().applyThemeToComponent(this);
    }

    private static JPanel labeled(String title, Component content) {
        JLabel label = new JLabel(title);
        label.setFont(label.getFont().deriveFont(Font.BOLD, label.getFont().getSize() * 1.5f));
        label.setBorder(BorderFactory.createEmptyBorder(2, 12, 2, 4));

        JPanel panel = new JPanel(new BorderLayout());
        panel.add(label, BorderLayout.NORTH);
        panel.add(content, BorderLayout.CENTER);
        return panel;
    }
}
