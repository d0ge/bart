package burp;

import burp.api.montoya.MontoyaApi;

public class ApiHolder {
    private static MontoyaApi api;

    /**
     * Sets the MontoyaApi instance.
     * Should be called once during initialization by LiveTestingController.
     *
     * @param montoyaApi The MontoyaApi instance to store
     */
    public static void set(MontoyaApi montoyaApi) {
        api = montoyaApi;
    }

    /**
     * Returns the stored MontoyaApi instance.
     *
     * @return The MontoyaApi instance, or null if not initialized
     */
    public static MontoyaApi get() {
        return api;
    }

    /**
     * Checks if the API has been initialized.
     *
     * @return true if the API is set, false otherwise
     */
    public static boolean isInitialized() {
        return api != null;
    }
}
