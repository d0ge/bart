package burp.mcp.adapters;

import burp.api.montoya.http.message.HttpRequestResponse;
import burp.repeater.RepeaterEntry;
import burp.repeater.RepeaterStore;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class RepeaterAdapter implements DataSourceAdapter<HttpRequestResponse, Map<String, Object>> {

    @Override
    public String getSourceName() {
        return "repeater";
    }

    @Override
    public List<HttpRequestResponse> getItems(Map<String, Object> filterArgs) throws DataSourceException {
        List<RepeaterEntry> entries = RepeaterStore.getInstance().getAll();

        if (filterArgs.containsKey("id")) {
            int targetId = parseIntId(filterArgs.get("id"));
            for (RepeaterEntry entry : entries) {
                if (entry.id() == targetId) {
                    return List.of(toRequestResponse(entry));
                }
            }
            throw new DataSourceException("No repeater entry found with ID: " + targetId);
        }

        return entries.stream().map(this::toRequestResponse).toList();
    }

    @Override
    public Map<String, Object> itemToMap(HttpRequestResponse item) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("url", item.request().url());
        if (item.hasResponse()) {
            map.put("status_code", item.response().statusCode());
        }
        return map;
    }

    @Override
    public HttpRequestResponse getItemById(Object id) throws DataSourceException {
        return toRequestResponse(findById(id));
    }

    @Override
    public HttpRequestResponse getRequestResponseById(Object id) throws DataSourceException {
        return getItemById(id);
    }

    private RepeaterEntry findById(Object id) throws DataSourceException {
        int targetId = parseIntId(id);
        for (RepeaterEntry entry : RepeaterStore.getInstance().getAll()) {
            if (entry.id() == targetId) {
                return entry;
            }
        }
        throw new DataSourceException("No repeater entry found with ID: " + targetId);
    }

    private HttpRequestResponse toRequestResponse(RepeaterEntry entry) {
        return HttpRequestResponse.httpRequestResponse(entry.request(), entry.response());
    }

    private int parseIntId(Object id) throws DataSourceException {
        if (id instanceof Number n) {
            return n.intValue();
        } else if (id instanceof String s) {
            try {
                return Integer.parseInt(s);
            } catch (NumberFormatException e) {
                throw new DataSourceException("ID must be a valid integer for repeater source. Got: " + id);
            }
        }
        throw new DataSourceException("ID must be an integer or string for repeater source. Got: " + id.getClass().getName());
    }
}