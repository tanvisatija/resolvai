package com.resolveai.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.HashMap;
import java.util.Map;

/**
 * Adapts platform-injected environment variables to what the application expects, so a managed
 * host needs as little manual configuration as possible.
 *
 * <p>Two adaptations:
 *
 * <ul>
 *   <li><b>Database URL.</b> Railway, Render, and Heroku inject {@code DATABASE_URL} as a
 *       {@code postgresql://user:pass@host:port/db} URI. The JDBC driver cannot read that form, so
 *       it is rewritten here, along with the credentials embedded in it. A {@code jdbc:} URL is
 *       left alone, which is what local development and Docker Compose supply.
 *   <li><b>Cookie flags.</b> A managed host terminates TLS in front of the app, so the refresh
 *       cookie must be {@code Secure}, and it is cross-site whenever the dashboard sits on a
 *       different subdomain. Detecting the platform lets those default correctly instead of
 *       silently logging users out.
 * </ul>
 *
 * <p><b>On precedence.</b> This contributes the environment-variable names that {@code
 * application.yml} interpolates ({@code DATABASE_URL}, {@code COOKIE_SECURE}, …) rather than the
 * Spring properties they feed. It has to: {@code application.yml} binds
 * {@code spring.datasource.url: ${DATABASE_URL:...}} explicitly, and a config-data property source
 * outranks anything appended after it — so contributing {@code spring.datasource.url} is silently
 * discarded. Rewriting the variable the placeholder reads is what actually takes effect, and it
 * requires being ahead of the OS environment, hence {@code addFirst}.
 *
 * <p>Nothing is contributed for a value the operator has already set, so an explicit environment
 * variable still wins despite the ordering.
 */
public class PlatformEnvironmentPostProcessor implements EnvironmentPostProcessor {

    static final String PROPERTY_SOURCE_NAME = "resolveaiPlatformDefaults";

    /** Markers each platform injects; the closest thing to a reliable "am I hosted" signal. */
    private static final String[] PLATFORM_MARKERS = {"RAILWAY_ENVIRONMENT", "RENDER"};

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        Map<String, Object> overrides = new HashMap<>();

        applyDatabaseUrl(environment, overrides);
        applyCookieDefaults(environment, overrides);

        if (!overrides.isEmpty()) {
            environment.getPropertySources().addFirst(new MapPropertySource(PROPERTY_SOURCE_NAME, overrides));
        }
    }

    private void applyDatabaseUrl(ConfigurableEnvironment environment, Map<String, Object> overrides) {
        String databaseUrl = environment.getProperty("DATABASE_URL");
        if (databaseUrl == null || databaseUrl.isBlank() || databaseUrl.startsWith("jdbc:")) {
            return;
        }
        JdbcCoordinates coordinates = parsePostgresUri(databaseUrl);
        if (coordinates == null) {
            return;
        }
        overrides.put("DATABASE_URL", coordinates.url());
        // Credentials travel inside the URI, and the JDBC form drops them, so they are surfaced
        // under the names application.yml reads. An explicit setting is left untouched.
        if (coordinates.username() != null && environment.getProperty("DATABASE_USERNAME") == null) {
            overrides.put("DATABASE_USERNAME", coordinates.username());
        }
        if (coordinates.password() != null && environment.getProperty("DATABASE_PASSWORD") == null) {
            overrides.put("DATABASE_PASSWORD", coordinates.password());
        }
    }

    private void applyCookieDefaults(ConfigurableEnvironment environment, Map<String, Object> overrides) {
        if (!isManagedPlatform(environment)) {
            return;
        }
        if (environment.getProperty("COOKIE_SECURE") == null) {
            overrides.put("COOKIE_SECURE", "true");
        }
        if (environment.getProperty("COOKIE_SAME_SITE") == null) {
            overrides.put("COOKIE_SAME_SITE", "None");
        }
    }

    /** True when any supported platform marker is present in the environment. */
    private boolean isManagedPlatform(ConfigurableEnvironment environment) {
        for (String marker : PLATFORM_MARKERS) {
            if (environment.getProperty(marker) != null) {
                return true;
            }
        }
        return false;
    }

    /**
     * Converts a {@code postgres://} or {@code postgresql://} URI into JDBC coordinates. Returns
     * null for anything unparseable rather than throwing, so a malformed value surfaces as a normal
     * connection error instead of a startup crash inside environment processing.
     */
    static JdbcCoordinates parsePostgresUri(String value) {
        URI uri;
        try {
            uri = new URI(value);
        } catch (URISyntaxException e) {
            return null;
        }
        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equals("postgres") || scheme.equals("postgresql"))) {
            return null;
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            return null;
        }

        StringBuilder jdbcUrl = new StringBuilder("jdbc:postgresql://").append(host);
        if (uri.getPort() != -1) {
            jdbcUrl.append(':').append(uri.getPort());
        }
        String path = uri.getPath();
        jdbcUrl.append(path == null || path.isBlank() ? "/" : path);
        if (uri.getQuery() != null && !uri.getQuery().isBlank()) {
            // Preserves options the platform appends, sslmode being the common one.
            jdbcUrl.append('?').append(uri.getQuery());
        }

        String username = null;
        String password = null;
        String userInfo = uri.getUserInfo();
        if (userInfo != null && !userInfo.isBlank()) {
            int separator = userInfo.indexOf(':');
            if (separator >= 0) {
                username = decode(userInfo.substring(0, separator));
                password = decode(userInfo.substring(separator + 1));
            } else {
                username = decode(userInfo);
            }
        }
        return new JdbcCoordinates(jdbcUrl.toString(), username, password);
    }

    /** Credentials in a URI are percent-encoded; the JDBC driver wants them decoded. */
    private static String decode(String value) {
        return java.net.URLDecoder.decode(value, java.nio.charset.StandardCharsets.UTF_8);
    }

    record JdbcCoordinates(String url, String username, String password) {}
}
