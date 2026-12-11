package burp.mcp;

import jakarta.servlet.http.HttpServlet;
import org.eclipse.jetty.ee10.servlet.ServletContextHandler;
import org.eclipse.jetty.ee10.servlet.ServletHolder;
import org.eclipse.jetty.server.Server;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;

/**
 * A simple HTTP server implementation based on Jetty. This class provides methods to configure and
 * start an HTTP server that can host a servlet.
 *
 * @author <a href="https://github.com/codeboyzhou">codeboyzhou</a>
 */
public class HttpServer {
    /**
     * Logger instance for logging server events and errors.
     */
    private static final Logger log = LoggerFactory.getLogger(HttpServer.class);

    /**
     * Default context path for the servlet.
     */
    private static final String DEFAULT_SERVLET_CONTEXT_PATH = "/";

    /**
     * Default path mapping for the servlet.
     */
    private static final String DEFAULT_SERVLET_PATH = "/*";

    /**
     * The servlet to be hosted by this HTTP server.
     */
    private HttpServlet servlet;

    /**
     * The port on which the HTTP server will listen.
     */
    private int port;

    /**
     * The Jetty server instance for lifecycle management.
     */
    private Server jettyServer;

    /**
     * Sets the servlet to be hosted by this HTTP server.
     *
     * @param servlet the servlet to host
     * @return this HttpServer instance for method chaining
     */
    public HttpServer use(HttpServlet servlet) {
        this.servlet = servlet;
        return this;
    }

    /**
     * Sets the port on which the HTTP server will listen.
     *
     * @param port the port number
     * @return this HttpServer instance for method chaining
     */
    public HttpServer bind(int port) {
        this.port = port;
        return this;
    }

    /**
     * Starts the HTTP server with the configured servlet and port. This method is non-blocking
     * and returns immediately after starting the server. Jetty manages its own thread pool for
     * handling requests. The server will automatically shut down when the JVM receives a
     * shutdown signal.
     */
    public void start() {

        ServletContextHandler handler = new ServletContextHandler(ServletContextHandler.NO_SESSIONS);
        handler.setContextPath(DEFAULT_SERVLET_CONTEXT_PATH);

        ServletHolder servletHolder = new ServletHolder(servlet);
        handler.addServlet(servletHolder, DEFAULT_SERVLET_PATH);

        jettyServer = new Server(port);
        jettyServer.setHandler(handler);
        jettyServer.setStopAtShutdown(true);
        jettyServer.setStopTimeout(Duration.ofSeconds(10).toMillis());

        try {
            jettyServer.start();
            log.info("Jetty-based HTTP server started on http://127.0.0.1:{}", port);
        } catch (Exception e) {
            log.error("Error starting HTTP server on http://127.0.0.1:{}", port, e);
            throw new RuntimeException("Failed to start HTTP server", e);
        }
    }

    /**
     * Stops the HTTP server gracefully.
     *
     * @throws Exception if an error occurs while stopping the server
     */
    public void stop() throws Exception {
        if (jettyServer != null && jettyServer.isStarted()) {
            log.info("Stopping HTTP server");
            jettyServer.stop();
        }
    }

}
