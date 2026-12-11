package burp.repeater;

import burp.api.montoya.http.message.requests.HttpRequest;
import burp.api.montoya.http.message.responses.HttpResponse;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

public final class RepeaterStore {

    private static final RepeaterStore INSTANCE = new RepeaterStore();
    private static final int MAX_ENTRIES = 65_536;

    private final CopyOnWriteArrayList<RepeaterEntry> entries = new CopyOnWriteArrayList<>();
    private final AtomicInteger idCounter = new AtomicInteger(1);
    private final CopyOnWriteArrayList<Runnable> changeListeners = new CopyOnWriteArrayList<>();

    private RepeaterStore() {}

    public static RepeaterStore getInstance() {
        return INSTANCE;
    }

    public RepeaterEntry add(HttpRequest req, HttpResponse resp, long responseTimeMs, RepeaterSource source) {
        int id = idCounter.getAndIncrement();
        int statusCode = resp != null ? resp.statusCode() : 0;
        int length = resp != null ? resp.toByteArray().length() : 0;
        int contentLength = resp != null ? resp.body().length() : 0;
        RepeaterEntry entry = new RepeaterEntry(
                id, req, resp, statusCode, length, contentLength, responseTimeMs,
                "", System.currentTimeMillis(), source);
        entries.add(entry);
        if (entries.size() > MAX_ENTRIES) {
            entries.removeFirst();
        }
        fireChangeListeners();
        return entry;
    }

    public void updateNotes(int id, String notes) {
        for (int i = 0; i < entries.size(); i++) {
            RepeaterEntry entry = entries.get(i);
            if (entry.id() == id) {
                entries.set(i, entry.withNotes(notes));
                fireChangeListeners();
                return;
            }
        }
    }

    public List<RepeaterEntry> getAll() {
        return Collections.unmodifiableList(new ArrayList<>(entries));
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
