package burp.mcp.adapters;

import burp.ApiHolder;
import burp.api.montoya.core.Annotations;
import burp.api.montoya.http.message.HttpRequestResponse;
import burp.api.montoya.http.message.requests.HttpRequest;
import burp.api.montoya.http.message.responses.HttpResponse;
import burp.api.montoya.organizer.Organizer;
import burp.api.montoya.organizer.OrganizerItem;
import burp.mcp.helpers.MarkdownFormatter;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Adapter for retrieving and converting Burp Organizer items.
 */
public class OrganizerAdapter implements DataSourceAdapter<OrganizerItem, Map<String, Object>> {

    private static final int BODY_PREVIEW_LENGTH = 100;

    public OrganizerAdapter() {
    }

    @Override
    public String getSourceName() {
        return "organizer";
    }

    @Override
    public List<OrganizerItem> getItems(Map<String, Object> filterArgs) throws DataSourceException {
        try {
            Organizer organizer = ApiHolder.get().organizer();
            List<OrganizerItem> items = organizer.items();

            if (filterArgs.containsKey("id")) {
                int itemId = parseIntId(filterArgs.get("id"));
                for (OrganizerItem item : items) {
                    if (item.id() == itemId) {
                        return List.of(item);
                    }
                }
                throw new DataSourceException("No organizer item found with ID: " + itemId);
            }

            // Pagination filters: from, to, limit
            if (filterArgs.containsKey("from") || filterArgs.containsKey("to") || filterArgs.containsKey("limit")) {
                int from  = filterArgs.containsKey("from")  ? parseIntId(filterArgs.get("from"))  : 0;
                int to    = filterArgs.containsKey("to")    ? parseIntId(filterArgs.get("to"))    : Integer.MAX_VALUE;
                int limit = filterArgs.containsKey("limit") ? parseIntId(filterArgs.get("limit")) : Integer.MAX_VALUE;

                List<OrganizerItem> filtered = new ArrayList<>();
                for (OrganizerItem item : items) {
                    if (item.id() >= from && item.id() <= to) {
                        filtered.add(item);
                        if (filtered.size() >= limit) break;
                    }
                }
                return filtered;
            }

            return items;
        } catch (Exception e) {
            throw new DataSourceException(e);
        }
    }

    @Override
    public Map<String, Object> itemToMap(OrganizerItem item) {
        Map<String, Object> map = new LinkedHashMap<>();

        // Basic item info
        map.put("id", item.id());
        map.put("status", item.status().name());

        // Request info
        HttpRequest request = item.request();
        map.put("url", request.url());
        map.put("request", MarkdownFormatter.formatRequest(request));

        // Response info (if available)
        if (item.hasResponse()) {
            HttpResponse response = item.response();
            map.put("response", MarkdownFormatter.formatResponse(response));
        } else {
            map.put("response", null);
        }

        // Annotations
        Annotations annotations = item.annotations();
        map.put("annotations", annotations.notes());


        return map;
    }

    @Override
    public OrganizerItem getItemById(Object id) throws DataSourceException {
        try {
            int itemId = parseIntId(id);
            Organizer organizer = ApiHolder.get().organizer();
            for (OrganizerItem item : organizer.items()) {
                if (item.id() == itemId) {
                    return item;
                }
            }
            throw new DataSourceException("No organizer item found with ID: " + itemId);
        } catch (DataSourceException e) {
            throw e;
        } catch (Exception e) {
            throw new DataSourceException("Failed to retrieve organizer item by ID", e);
        }
    }

    @Override
    public HttpRequestResponse getRequestResponseById(Object id) throws DataSourceException {
        return getItemById(id); // OrganizerItem IS-A HttpRequestResponse
    }

    /**
     * Retrieves multiple organizer items as HttpRequestResponse objects by their IDs.
     * OrganizerItem extends HttpRequestResponse, so items can be used directly.
     *
     * @param ids List of organizer item IDs
     * @return List of HttpRequestResponse objects in the same order as the input IDs
     * @throws DataSourceException if any ID is not found
     */
    public List<HttpRequestResponse> getItemsAsRequestResponses(List<Integer> ids) throws DataSourceException {
        try {
            Organizer organizer = ApiHolder.get().organizer();
            List<OrganizerItem> items = organizer.items();

            List<HttpRequestResponse> result = new ArrayList<>();
            for (int targetId : ids) {
                boolean found = false;
                for (OrganizerItem item : items) {
                    if (item.id() == targetId) {
                        result.add(item);
                        found = true;
                        break;
                    }
                }
                if (!found) {
                    throw new DataSourceException("No organizer item found with ID: " + targetId);
                }
            }
            return result;
        } catch (DataSourceException e) {
            throw e;
        } catch (Exception e) {
            throw new DataSourceException("Failed to retrieve organizer items as request/responses", e);
        }
    }

    /**
     * Parses an ID value to an integer. Supports Integer and String formats.
     */
    private int parseIntId(Object id) throws DataSourceException {
        if (id instanceof Integer) {
            return (Integer) id;
        } else if (id instanceof Number) {
            return ((Number) id).intValue();
        } else if (id instanceof String) {
            try {
                return Integer.parseInt((String) id);
            } catch (NumberFormatException e) {
                throw new DataSourceException("ID must be a valid integer for organizer source. Got: " + id);
            }
        } else {
            throw new DataSourceException("ID must be an integer or string for organizer source. Got: " + id.getClass().getName());
        }
    }
}
