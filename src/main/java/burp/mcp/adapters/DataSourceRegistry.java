package burp.mcp.adapters;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe singleton registry for managing DataSourceAdapter instances.
 * Allows registration and lookup of adapters by their source name.
 */
public class DataSourceRegistry {

    private static final DataSourceRegistry INSTANCE = new DataSourceRegistry();

    private final ConcurrentHashMap<String, DataSourceAdapter<?, ?>> adapters;

    private DataSourceRegistry() {
        this.adapters = new ConcurrentHashMap<>();
    }

    /**
     * Returns the singleton instance of the registry.
     */
    public static DataSourceRegistry getInstance() {
        return INSTANCE;
    }

    /**
     * Registers a data source adapter.
     * The adapter's source name (from getSourceName()) is used as the registry key.
     *
     * @param adapter The adapter to register
     * @throws IllegalArgumentException If an adapter with the same source name is already registered
     */
    public void register(DataSourceAdapter<?, ?> adapter) {
        String sourceName = adapter.getSourceName().toLowerCase();
        DataSourceAdapter<?, ?> existing = adapters.putIfAbsent(sourceName, adapter);
        if (existing != null) {
            throw new IllegalArgumentException(
                    "Adapter for source '" + sourceName + "' is already registered");
        }
    }

    /**
     * Retrieves a registered adapter by source name (case-insensitive).
     *
     * @param sourceName The name of the data source
     * @return The registered adapter, or null if not found
     */
    public DataSourceAdapter<?, ?> getAdapter(String sourceName) {
        if (sourceName == null) {
            return null;
        }
        return adapters.get(sourceName.toLowerCase());
    }

    /**
     * Checks if an adapter is registered for the given source name (case-insensitive).
     *
     * @param sourceName The name of the data source
     * @return true if an adapter is registered, false otherwise
     */
    public boolean hasAdapter(String sourceName) {
        if (sourceName == null) {
            return false;
        }
        return adapters.containsKey(sourceName.toLowerCase());
    }

    /**
     * Returns the set of all registered source names.
     *
     * @return Unmodifiable set of registered source names
     */
    public Set<String> getRegisteredSources() {
        return adapters.keySet();
    }

    /**
     * Clears all registered adapters (primarily for testing).
     */
    void clear() {
        adapters.clear();
    }
}
