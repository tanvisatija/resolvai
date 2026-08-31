package com.resolveai.config;

import com.resolveai.config.PlatformEnvironmentPostProcessor.JdbcCoordinates;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PlatformEnvironmentPostProcessorTest {

    private final PlatformEnvironmentPostProcessor processor = new PlatformEnvironmentPostProcessor();

    // ---------------------------------------------------------------- URI parsing

    @Test
    void convertsAPlatformPostgresUriToJdbcCoordinates() {
        JdbcCoordinates coordinates = PlatformEnvironmentPostProcessor.parsePostgresUri(
                "postgresql://railway_user:s3cr3t@containers-us-west-1.railway.app:6543/railway");

        assertEquals("jdbc:postgresql://containers-us-west-1.railway.app:6543/railway", coordinates.url());
        assertEquals("railway_user", coordinates.username());
        assertEquals("s3cr3t", coordinates.password());
    }

    @Test
    void acceptsTheShorterPostgresScheme() {
        JdbcCoordinates coordinates =
                PlatformEnvironmentPostProcessor.parsePostgresUri("postgres://u:p@db.internal:5432/app");
        assertEquals("jdbc:postgresql://db.internal:5432/app", coordinates.url());
    }

    @Test
    void keepsQueryParametersSuchAsSslMode() {
        JdbcCoordinates coordinates = PlatformEnvironmentPostProcessor.parsePostgresUri(
                "postgresql://u:p@host:5432/app?sslmode=require");
        assertEquals("jdbc:postgresql://host:5432/app?sslmode=require", coordinates.url());
    }

    @Test
    void decodesPercentEncodedCredentials() {
        // Managed providers routinely generate passwords containing URI-reserved characters.
        JdbcCoordinates coordinates = PlatformEnvironmentPostProcessor.parsePostgresUri(
                "postgresql://user%40acme:p%40ss%2Fword@host:5432/app");
        assertEquals("user@acme", coordinates.username());
        assertEquals("p@ss/word", coordinates.password());
    }

    @Test
    void omitsThePortWhenTheUriDoesNot() {
        JdbcCoordinates coordinates =
                PlatformEnvironmentPostProcessor.parsePostgresUri("postgresql://u:p@host/app");
        assertEquals("jdbc:postgresql://host/app", coordinates.url());
    }

    @Test
    void returnsNullForValuesItShouldNotTouch() {
        assertNull(PlatformEnvironmentPostProcessor.parsePostgresUri("jdbc:postgresql://host:5432/app"));
        assertNull(PlatformEnvironmentPostProcessor.parsePostgresUri("mysql://u:p@host/app"));
        assertNull(PlatformEnvironmentPostProcessor.parsePostgresUri("not a uri at all"));
        assertNull(PlatformEnvironmentPostProcessor.parsePostgresUri("postgresql:///no-host"));
    }

    // ---------------------------------------------------------------- environment wiring

    @Test
    void populatesDatasourcePropertiesFromAPlatformDatabaseUrl() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("DATABASE_URL", "postgresql://u:p@host:5432/app");

        processor.postProcessEnvironment(environment, null);

        assertEquals("jdbc:postgresql://host:5432/app", environment.getProperty("spring.datasource.url"));
        assertEquals("u", environment.getProperty("spring.datasource.username"));
        assertEquals("p", environment.getProperty("spring.datasource.password"));
    }

    @Test
    void leavesAJdbcUrlAlone() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("DATABASE_URL", "jdbc:postgresql://localhost:5432/resolveai");

        processor.postProcessEnvironment(environment, null);

        // application.yml binds DATABASE_URL itself in this case; nothing should be contributed.
        assertNull(environment.getPropertySources().get("resolveaiPlatformDefaults"));
    }

    @Test
    void securesCookiesWhenRunningOnRailway() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("RAILWAY_ENVIRONMENT", "production");

        processor.postProcessEnvironment(environment, null);

        assertEquals("true", environment.getProperty("resolveai.cookie.secure"));
        assertEquals("None", environment.getProperty("resolveai.cookie.same-site"));
    }

    @Test
    void securesCookiesWhenRunningOnRender() {
        MockEnvironment environment = new MockEnvironment().withProperty("RENDER", "true");

        processor.postProcessEnvironment(environment, null);

        assertEquals("true", environment.getProperty("resolveai.cookie.secure"));
        assertEquals("None", environment.getProperty("resolveai.cookie.same-site"));
    }

    @Test
    void doesNotTouchCookiesOffPlatform() {
        MockEnvironment environment = new MockEnvironment();

        processor.postProcessEnvironment(environment, null);

        assertNull(environment.getProperty("resolveai.cookie.secure"));
    }

    @Test
    void anExplicitCookieSettingWins() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("RAILWAY_ENVIRONMENT", "production")
                .withProperty("COOKIE_SAME_SITE", "Lax");

        processor.postProcessEnvironment(environment, null);

        // The contributed default must not be added for a value the operator set deliberately.
        assertNull(environment.getProperty("resolveai.cookie.same-site"));
        assertEquals("true", environment.getProperty("resolveai.cookie.secure"));
    }
}
