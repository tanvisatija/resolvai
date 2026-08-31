package com.resolveai.config;

import com.resolveai.config.PlatformEnvironmentPostProcessor.JdbcCoordinates;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
    void rewritesTheDatabaseUrlVariableItselfRatherThanTheSpringProperty() {
        // application.yml binds spring.datasource.url from ${DATABASE_URL}. Contributing the Spring
        // property is discarded — the variable the placeholder reads is what has to change.
        MockEnvironment environment = new MockEnvironment()
                .withProperty("DATABASE_URL", "postgresql://u:p@host:5432/app");

        processor.postProcessEnvironment(environment, null);

        assertEquals("jdbc:postgresql://host:5432/app", environment.getProperty("DATABASE_URL"));
        assertEquals("u", environment.getProperty("DATABASE_USERNAME"));
        assertEquals("p", environment.getProperty("DATABASE_PASSWORD"));
    }

    @Test
    void contributedValuesOutrankTheSurroundingEnvironment() {
        // Added last, the source loses to application.yml and the raw postgres:// URI reaches
        // Hikari, which rejects it with "URL must start with 'jdbc'".
        MockEnvironment environment = new MockEnvironment()
                .withProperty("DATABASE_URL", "postgresql://u:p@host:5432/app");

        processor.postProcessEnvironment(environment, null);

        assertEquals(PROPERTY_SOURCE_FIRST,
                environment.getPropertySources().iterator().next().getName(),
                "the contributed source must sit ahead of the OS environment");
    }

    private static final String PROPERTY_SOURCE_FIRST = "resolveaiPlatformDefaults";

    @Test
    void leavesAJdbcUrlAlone() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("DATABASE_URL", "jdbc:postgresql://localhost:5432/resolveai");

        processor.postProcessEnvironment(environment, null);

        assertNull(environment.getPropertySources().get(PROPERTY_SOURCE_FIRST));
        assertEquals("jdbc:postgresql://localhost:5432/resolveai", environment.getProperty("DATABASE_URL"));
    }

    @Test
    void keepsExplicitCredentialsOverThoseEmbeddedInTheUri() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("DATABASE_URL", "postgresql://uri_user:uri_pass@host:5432/app")
                .withProperty("DATABASE_USERNAME", "explicit_user");

        processor.postProcessEnvironment(environment, null);

        assertEquals("explicit_user", environment.getProperty("DATABASE_USERNAME"));
        assertEquals("uri_pass", environment.getProperty("DATABASE_PASSWORD"));
    }

    @Test
    void securesCookiesWhenRunningOnRailway() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("RAILWAY_ENVIRONMENT", "production");

        processor.postProcessEnvironment(environment, null);

        assertEquals("true", environment.getProperty("COOKIE_SECURE"));
        assertEquals("None", environment.getProperty("COOKIE_SAME_SITE"));
    }

    @Test
    void securesCookiesWhenRunningOnRender() {
        MockEnvironment environment = new MockEnvironment().withProperty("RENDER", "true");

        processor.postProcessEnvironment(environment, null);

        assertEquals("true", environment.getProperty("COOKIE_SECURE"));
        assertEquals("None", environment.getProperty("COOKIE_SAME_SITE"));
    }

    @Test
    void doesNotTouchCookiesOffPlatform() {
        MockEnvironment environment = new MockEnvironment();

        processor.postProcessEnvironment(environment, null);

        assertNull(environment.getProperty("COOKIE_SECURE"));
        assertNull(environment.getPropertySources().get(PROPERTY_SOURCE_FIRST));
    }

    @Test
    void anExplicitCookieSettingWins() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("RAILWAY_ENVIRONMENT", "production")
                .withProperty("COOKIE_SAME_SITE", "Lax");

        processor.postProcessEnvironment(environment, null);

        assertEquals("Lax", environment.getProperty("COOKIE_SAME_SITE"));
        assertEquals("true", environment.getProperty("COOKIE_SECURE"));
    }

    @Test
    void thePlaceholderApplicationYmlUsesResolvesToTheJdbcForm() {
        // application.yml contains `url: ${DATABASE_URL:jdbc:postgresql://localhost:5432/resolveai}`.
        // Resolving that placeholder is the exact path that previously handed Hikari a postgres://
        // URI, so assert on it directly rather than on the contributed map.
        MockEnvironment environment = new MockEnvironment()
                .withProperty("DATABASE_URL", "postgresql://u:p@host:5432/app");

        processor.postProcessEnvironment(environment, null);

        assertEquals("jdbc:postgresql://host:5432/app",
                environment.resolvePlaceholders("${DATABASE_URL:jdbc:postgresql://localhost:5432/resolveai}"));
        assertEquals("u", environment.resolvePlaceholders("${DATABASE_USERNAME:resolveai}"));
        assertEquals("p", environment.resolvePlaceholders("${DATABASE_PASSWORD:resolveai}"));
    }

    @Test
    void theCookiePlaceholdersResolveToSecureCrossSiteValues() {
        MockEnvironment environment = new MockEnvironment().withProperty("RENDER", "true");

        processor.postProcessEnvironment(environment, null);

        assertEquals("true", environment.resolvePlaceholders("${COOKIE_SECURE:false}"));
        assertEquals("None", environment.resolvePlaceholders("${COOKIE_SAME_SITE:Lax}"));
    }

    @Test
    void handlesBothAdaptationsInOnePass() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("RENDER", "true")
                .withProperty("DATABASE_URL", "postgresql://u:p@host:5432/app");

        processor.postProcessEnvironment(environment, null);

        assertTrue(environment.getProperty("DATABASE_URL").startsWith("jdbc:"));
        assertEquals("true", environment.getProperty("COOKIE_SECURE"));
    }
}
