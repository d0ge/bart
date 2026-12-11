package burp.contextmenu;

import burp.api.montoya.http.message.HttpRequestResponse;
import burp.api.montoya.scanner.audit.issues.AuditIssue;
import burp.api.montoya.ui.contextmenu.AuditIssueContextMenuEvent;
import burp.api.montoya.ui.contextmenu.ContextMenuEvent;
import burp.api.montoya.ui.contextmenu.ContextMenuItemsProvider;
import burp.api.montoya.ui.contextmenu.MessageEditorHttpRequestResponse;
import burp.issues.Issue;
import burp.issues.IssueStore;
import burp.repeater.RepeaterSource;
import burp.repeater.RepeaterStore;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class McpContextMenuProvider implements ContextMenuItemsProvider {

    @Override
    public List<Component> provideMenuItems(AuditIssueContextMenuEvent event) {
        List<AuditIssue> issues = event.selectedIssues();
        if (issues.isEmpty()) {
            return List.of();
        }

        int maxReqRes = issues.stream()
                .mapToInt(i -> i.requestResponses().size())
                .max()
                .orElse(0);

        List<Component> items = new ArrayList<>();

        for (int idx = 0; idx < maxReqRes; idx++) {
            final int reqResIndex = idx;
            JMenuItem item = new JMenuItem("Send to MCP Issues (%d Req/Res)".formatted(reqResIndex + 1));
            item.addActionListener(e -> {
                for (AuditIssue auditIssue : issues) {
                    List<HttpRequestResponse> reqResList = auditIssue.requestResponses();
                    if (reqResList.size() <= reqResIndex) continue;
                    HttpRequestResponse reqRes = reqResList.get(reqResIndex);
                    IssueStore.getInstance().add(
                        Issue.builder()
                            .name(auditIssue.name())
                            .detail(auditIssue.detail())
                            .remediation(auditIssue.remediation())
                            .background(auditIssue.definition().background())
                            .remediationBackground(auditIssue.definition().remediation())
                            .severity(auditIssue.severity())
                            .confidence(auditIssue.confidence())
                            .host(auditIssue.httpService().host())
                            .path(reqRes.request().path())
                            .request(reqRes.request())
                            .response(reqRes.hasResponse() ? reqRes.response() : null)
                            .build()
                    );
                }
            });
            items.add(item);
        }

        return items;
    }

    @Override
    public List<Component> provideMenuItems(ContextMenuEvent event) {
        List<HttpRequestResponse> reqResList = event.selectedRequestResponses();
        if (reqResList.isEmpty()) {
            reqResList = event.messageEditorRequestResponse()
                .map(e -> List.of(e.requestResponse()))
                .orElse(List.of());
        }
        if (reqResList.isEmpty()) {
            return List.of();
        }

        List<HttpRequestResponse> finalList = reqResList;
        JMenuItem item = new JMenuItem("Send to MCP Repeater");
        item.addActionListener(e -> {
            for (HttpRequestResponse reqRes : finalList) {
                RepeaterStore.getInstance().add(
                    reqRes.request(),
                    reqRes.hasResponse() ? reqRes.response() : null,
                    0L,
                    RepeaterSource.MANUAL
                );
            }
        });

        return List.of(item);
    }
}