package burp.mcp.helpers;

import burp.api.montoya.http.message.params.HttpParameter;
import burp.api.montoya.http.message.params.HttpParameterType;
import burp.api.montoya.http.message.requests.HttpRequest;

/**
 * Helper class for modifying HTTP requests with parameters and headers.
 */
public class RequestModifier {

    /**
     * Modifies an HTTP request by adding or updating a parameter.
     * Accepts parameter type names that match Burp's HttpParameterType enum (case-insensitive).
     * Supported types: URL, COOKIE, BODY
     *
     * @param request       The original request
     * @param parameterType The type of parameter (URL, COOKIE, or BODY - case-insensitive)
     * @param name          The parameter name
     * @param value         The parameter value
     * @return The modified request
     * @throws IllegalArgumentException if the parameter type is invalid or unsupported
     */
    public static HttpRequest modifyRequest(HttpRequest request, String parameterType,
                                            String name, String value) {
        if (request == null) {
            throw new IllegalArgumentException("Request cannot be null");
        }
        if (parameterType == null || parameterType.isBlank()) {
            throw new IllegalArgumentException("Parameter type cannot be null or blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Parameter name cannot be null or blank");
        }
        if (value == null) {
            value = "";
        }

        // Parse the parameter type string to Burp's HttpParameterType enum
        HttpParameterType type;
        try {
            type = HttpParameterType.valueOf(parameterType.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "Invalid parameter type: " + parameterType +
                            ". Valid types: " + HttpParameterType.URL + ", " +
                            HttpParameterType.COOKIE + ", " + HttpParameterType.BODY);
        }

        // Create parameter based on the enum type
        HttpParameter parameter = switch (type) {
            case URL -> HttpParameter.urlParameter(name, value);
            case COOKIE -> HttpParameter.cookieParameter(name, value);
            case BODY -> HttpParameter.bodyParameter(name, value);
            default -> throw new IllegalArgumentException(
                    "Unsupported parameter type: " + type +
                            ". Supported types: " + HttpParameterType.URL + ", " +
                            HttpParameterType.COOKIE + ", " + HttpParameterType.BODY);
        };

        return request.withParameter(parameter);
    }

    /**
     * Modifies an HTTP request by changing the path.
     * This will remove all existing URL parameters from the request.
     *
     * @param request The original request
     * @param path    The new path (e.g., /api/v2/users)
     * @return The modified request with new path and no URL parameters
     * @throws IllegalArgumentException if parameters are invalid
     */
    public static HttpRequest changePath(HttpRequest request, String path) {
        if (request == null) {
            throw new IllegalArgumentException("Request cannot be null");
        }
        if (path == null || path.isBlank()) {
            throw new IllegalArgumentException("Path cannot be null or blank");
        }

        return request.withPath(path);
    }

    /**
     * Modifies an HTTP request by performing an action on a header.
     * Supports ADD, REMOVE, and UPDATE actions.
     *
     * @param request The original request
     * @param action  The action to perform (ADD, REMOVE, UPDATE - case-insensitive)
     * @param name    The header name
     * @param value   The header value (not required for REMOVE action)
     * @return The modified request
     * @throws IllegalArgumentException if parameters are invalid
     */
    public static HttpRequest modifyHeader(HttpRequest request, String action,
                                           String name, String value) {
        if (request == null) {
            throw new IllegalArgumentException("Request cannot be null");
        }
        if (action == null || action.isBlank()) {
            throw new IllegalArgumentException("Action cannot be null or blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Header name cannot be null or blank");
        }

        // Parse the action string to HeaderAction enum
        HeaderAction headerAction;
        try {
            headerAction = HeaderAction.valueOf(action.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "Invalid action: " + action +
                            ". Valid actions: " + HeaderAction.ADD + ", " +
                            HeaderAction.REMOVE + ", " + HeaderAction.UPDATE);
        }

        return switch (headerAction) {
            case ADD -> {
                if (value == null) {
                    value = "";
                }
                yield request.withAddedHeader(name, value);
            }
            case REMOVE -> request.withRemovedHeader(name);
            case UPDATE -> {
                if (value == null) {
                    value = "";
                }
                yield request.withUpdatedHeader(name, value);
            }
        };
    }

    /**
     * Header modification actions.
     */
    public enum HeaderAction {
        ADD,
        REMOVE,
        UPDATE
    }
}
