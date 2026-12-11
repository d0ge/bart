package burp.issues;

import burp.api.montoya.http.message.HttpRequestResponse;
import burp.api.montoya.persistence.PersistedList;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

public class IssueStore {

    private static final IssueStore INSTANCE = new IssueStore();

    private final List<Issue> issues = new CopyOnWriteArrayList<>();
    private final AtomicInteger idCounter = new AtomicInteger(1);
    private final List<Runnable> changeListeners = new CopyOnWriteArrayList<>();
    private PersistedList<HttpRequestResponse> persistedList;

    private IssueStore() {}

    public static IssueStore getInstance() {
        return INSTANCE;
    }

    public void init(PersistedList<HttpRequestResponse> list) {
        this.persistedList = list;
        int maxId = 0;
        for (HttpRequestResponse entry : list) {
            try {
                Issue issue = IssueSerializer.fromEntry(entry);
                issues.add(issue);
                if (issue.id() > maxId) {
                    maxId = issue.id();
                }
            } catch (Exception ignored) {
                // skip corrupt entries
            }
        }
        idCounter.set(maxId + 1);
        fireChangeListeners();
    }

    public Issue add(Issue issue) {
        Issue withId = issue.withId(idCounter.getAndIncrement());
        issues.add(withId);
        if (persistedList != null) {
            persistedList.add(IssueSerializer.toEntry(withId));
        }
        fireChangeListeners();
        return withId;
    }

    public Issue update(int id, Issue patch) {
        for (int i = 0; i < issues.size(); i++) {
            Issue existing = issues.get(i);
            if (existing.id() == id) {
                Issue updated = Issue.builder()
                        .id(id)
                        .name(patch.name() != null ? patch.name() : existing.name())
                        .host(patch.host() != null ? patch.host() : existing.host())
                        .path(patch.path() != null ? patch.path() : existing.path())
                        .severity(patch.severity() != null ? patch.severity() : existing.severity())
                        .confidence(patch.confidence() != null ? patch.confidence() : existing.confidence())
                        .description(patch.description() != null ? patch.description() : existing.description())
                        .detail(patch.detail() != null ? patch.detail() : existing.detail())
                        .background(patch.background() != null ? patch.background() : existing.background())
                        .remediation(patch.remediation() != null ? patch.remediation() : existing.remediation())
                        .remediationBackground(patch.remediationBackground() != null ? patch.remediationBackground() : existing.remediationBackground())
                        .references(!patch.references().isEmpty() ? patch.references() : existing.references())
                        .request(patch.request() != null ? patch.request() : existing.request())
                        .response(patch.response() != null ? patch.response() : existing.response())
                        .build();
                issues.set(i, updated);
                if (persistedList != null) {
                    for (int j = persistedList.size() - 1; j >= 0; j--) {
                        try {
                            if (IssueSerializer.fromEntry(persistedList.get(j)).id() == id) {
                                persistedList.remove(j);
                                persistedList.add(IssueSerializer.toEntry(updated));
                                break;
                            }
                        } catch (Exception ignored) {}
                    }
                }
                fireChangeListeners();
                return updated;
            }
        }
        return null;
    }

    public void deleteAll() {
        issues.clear();
        if (persistedList != null) {
            for (int i = persistedList.size() - 1; i >= 0; i--) {
                persistedList.remove(i);
            }
        }
        fireChangeListeners();
    }

    public boolean delete(int id) {
        boolean removed = issues.removeIf(issue -> issue.id() == id);
        if (removed && persistedList != null) {
            for (int i = persistedList.size() - 1; i >= 0; i--) {
                try {
                    if (IssueSerializer.fromEntry(persistedList.get(i)).id() == id) {
                        persistedList.remove(i);
                        break;
                    }
                } catch (Exception ignored) {}
            }
        }
        if (removed) {
            fireChangeListeners();
        }
        return removed;
    }

    public List<Issue> getAll() {
        return Collections.unmodifiableList(new ArrayList<>(issues));
    }

    public void addChangeListener(Runnable listener) {
        changeListeners.add(listener);
    }

    private void fireChangeListeners() {
        for (Runnable listener : changeListeners) {
            listener.run();
        }
    }
}
