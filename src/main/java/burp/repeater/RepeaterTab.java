package burp.repeater;

import burp.ApiHolder;
import burp.api.montoya.MontoyaApi;
import burp.api.montoya.http.message.HttpRequestResponse;
import burp.api.montoya.ui.editor.EditorOptions;
import burp.api.montoya.ui.editor.HttpRequestEditor;
import burp.api.montoya.ui.editor.HttpResponseEditor;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public class RepeaterTab extends JPanel {

    private final RepeaterTableModel tableModel;
    private final HttpRequestEditor requestEditor;
    private final HttpResponseEditor responseEditor;

    public RepeaterTab(MontoyaApi api) {
        setLayout(new BorderLayout());

        tableModel = new RepeaterTableModel();
        tableModel.applyFilter("", EnumSet.allOf(RepeaterSource.class));

        requestEditor = api.userInterface().createHttpRequestEditor();
        responseEditor = api.userInterface().createHttpResponseEditor(EditorOptions.READ_ONLY);

        // Search box
        JTextField searchField = new JTextField(25);
        searchField.setToolTipText("Search repeater history...");

        JCheckBox mcpCheck = new JCheckBox("MCP", true);
        JCheckBox manualCheck = new JCheckBox("Manual", true);

        Runnable filter = () -> {
            Set<RepeaterSource> sources = EnumSet.noneOf(RepeaterSource.class);
            if (mcpCheck.isSelected())    sources.add(RepeaterSource.MCP);
            if (manualCheck.isSelected()) sources.add(RepeaterSource.MANUAL);
            tableModel.applyFilter(searchField.getText(), sources);
        };

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e)  { filter.run(); }
            @Override public void removeUpdate(DocumentEvent e)  { filter.run(); }
            @Override public void changedUpdate(DocumentEvent e) { filter.run(); }
        });

        mcpCheck.addActionListener(e -> filter.run());
        manualCheck.addActionListener(e -> filter.run());

        JPanel filterPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        JLabel filterLabel = new JLabel("Filter:");
        filterLabel.setFont(filterLabel.getFont().deriveFont(Font.BOLD));
        filterPanel.add(filterLabel);
        filterPanel.add(mcpCheck);
        filterPanel.add(manualCheck);

        JPanel searchInner = new JPanel(new BorderLayout(4, 0));
        searchInner.add(new JLabel("Search: "), BorderLayout.WEST);
        searchInner.add(searchField, BorderLayout.CENTER);

        JPanel searchPanel = new JPanel(new BorderLayout(8, 0));
        searchPanel.add(filterPanel, BorderLayout.WEST);
        searchPanel.add(searchInner, BorderLayout.EAST);
        searchPanel.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));

        // Table
        JTable table = new RepeaterTable(tableModel);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        TableRowSorter<RepeaterTableModel> sorter = new TableRowSorter<>(tableModel);
        sorter.setSortKeys(List.of(new RowSorter.SortKey(0, SortOrder.DESCENDING)));
        table.setRowSorter(sorter);

        ((DefaultTableCellRenderer) table.getTableHeader().getDefaultRenderer())
                .setHorizontalAlignment(SwingConstants.LEFT);

        JScrollPane tableScroll = new JScrollPane(table);
        tableScroll.getViewport().addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                int total = tableScroll.getViewport().getWidth();
                int[] pct = RepeaterTableColumns.columnWidthPercentages();
                for (int i = 0; i < pct.length; i++) {
                    table.getColumnModel().getColumn(i).setPreferredWidth(total * pct[i] / 100);
                }
            }
        });

        // Send button
        JButton sendButton = new JButton("Send");
        sendButton.setBackground(new Color(219, 97, 47));
        sendButton.setForeground(Color.WHITE);
        sendButton.setOpaque(true);
        sendButton.setBorderPainted(false);

        JPanel controlPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        controlPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, UIManager.getColor("Separator.foreground")),
                BorderFactory.createEmptyBorder(4, 4, 4, 4)));
        controlPanel.add(sendButton);

        // Request/Response split
        JSplitPane editorSplit = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT,
                labeled("Request", requestEditor.uiComponent()),
                labeled("Response", responseEditor.uiComponent()));
        editorSplit.setResizeWeight(0.5);

        // Bottom panel: control panel on top, editors below
        JPanel bottomPanel = new JPanel(new BorderLayout());
        bottomPanel.add(controlPanel, BorderLayout.NORTH);
        bottomPanel.add(editorSplit, BorderLayout.CENTER);

        // Main vertical split
        JSplitPane mainSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableScroll, bottomPanel);
        mainSplit.setResizeWeight(0.2);
        mainSplit.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                mainSplit.setDividerLocation(0.2);
                mainSplit.removeComponentListener(this);
            }
        });

        // Row selection listener
        table.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            int row = table.getSelectedRow();
            if (row < 0) return;
            int modelRow = table.convertRowIndexToModel(row);
            RepeaterEntry entry = tableModel.getEntryAt(modelRow);
            if (entry == null) return;
            if (entry.request() != null) {
                requestEditor.setRequest(entry.request());
            }
            if (entry.response() != null) {
                responseEditor.setResponse(entry.response());
            }
        });

        // Send button action (wrapped in SwingWorker to avoid freezing UI)
        sendButton.addActionListener(e -> {
            burp.api.montoya.http.message.requests.HttpRequest req = requestEditor.getRequest();
            if (req == null) return;
            new SwingWorker<RepeaterEntry, Void>() {
                @Override
                protected RepeaterEntry doInBackground() {
                    long start = System.currentTimeMillis();
                    HttpRequestResponse result = ApiHolder.get().http().sendRequest(req);
                    long responseTimeMs = System.currentTimeMillis() - start;
                    return RepeaterStore.getInstance().add(
                            result.request(),
                            result.hasResponse() ? result.response() : null,
                            responseTimeMs, RepeaterSource.MANUAL);
                }
            }.execute();
        });

        // Change listener for store updates
        RepeaterStore.getInstance().addChangeListener(() ->
                SwingUtilities.invokeLater(filter::run)
        );

        // Ctrl+Enter hotkey scoped to this tab
        KeyStroke ctrlEnter = KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ENTER,
                Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx());
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(ctrlEnter, "sendRequest");
        getActionMap().put("sendRequest", new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                sendButton.doClick();
            }
        });

        add(searchPanel, BorderLayout.NORTH);
        add(mainSplit, BorderLayout.CENTER);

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
