package burp.mcp.adapters;

import burp.api.montoya.http.message.HttpRequestResponse;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Generic interface for adapting Burp Suite data sources (Organizer, Proxy, SiteMap) to MCP tools.
 *
 * @param <T> The type of items returned by the data source (e.g., OrganizerItem, ProxyHttpRequestResponse)
 * @param <F> The type of filter arguments (typically Map<String, Object>)
 */
public interface DataSourceAdapter<T, F> {

    /**
     * Returns the unique name of this data source (e.g., "organizer", "proxy", "sitemap").
     * Used for registration and lookup in the DataSourceRegistry.
     */
    String getSourceName();

    /**
     * Retrieves items from the data source, optionally filtered by the provided filter arguments.
     *
     * @param filterArgs Filter criteria to apply (implementation-specific)
     * @return List of items matching the filter criteria
     * @throws DataSourceException If an error occurs during retrieval
     */
    List<T> getItems(F filterArgs) throws DataSourceException;

    /**
     * Converts a single data source item to a JSON-compatible map representation.
     *
     * @param item The item to convert
     * @return Map representation suitable for JSON serialization
     */
    Map<String, Object> itemToMap(T item);

    /**
     * Converts a list of data source items to JSON-compatible map representations.
     * Default implementation uses itemToMap() for each item.
     *
     * @param items List of items to convert
     * @return List of map representations suitable for JSON serialization
     */
    default List<Map<String, Object>> itemsToMaps(List<T> items) {
        return items.stream()
                .map(this::itemToMap)
                .collect(Collectors.toList());
    }

    /**
     * Retrieves a single item by its ID from this data source.
     * Default implementation returns null (subclasses can override).
     *
     * @param id The unique identifier of the item
     * @return The item object, or null if not found
     * @throws DataSourceException if an error occurs retrieving the item
     */
    default T getItemById(Object id) throws DataSourceException {
        return null;
    }

    /**
     * Retrieves a single HttpRequestResponse by its ID from this data source.
     *
     * @param id The unique identifier of the item
     * @return The HttpRequestResponse object
     * @throws DataSourceException if the item is not found or has no associated request
     */
    HttpRequestResponse getRequestResponseById(Object id) throws DataSourceException;

    /**
     * Validates the provided filter arguments.
     *
     * @param filterArgs Filter arguments to validate
     * @throws IllegalArgumentException If the filter arguments are invalid
     */
//    void validateFilterArgs(F filterArgs) throws IllegalArgumentException;
}
