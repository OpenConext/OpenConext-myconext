package myconext.notifications;

import com.fasterxml.jackson.core.type.TypeReference;
import com.github.tomakehurst.wiremock.junit.WireMockRule;
import io.restassured.http.ContentType;
import myconext.AbstractIntegrationTest;
import org.junit.Rule;
import org.junit.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.TestPropertySource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static io.restassured.RestAssured.given;
import static org.junit.Assert.assertEquals;

/**
 * The feature flag is enabled, so the notifications are fetched from the remote API (WireMock).
 * See {@link NotificationsControllerDisabledTest} for the mock notifications.
 */
@TestPropertySource(properties = "notifications-configuration.enabled=true")
public class NotificationsControllerTest extends AbstractIntegrationTest {

    // Must match notifications-configuration.base_url in application.yml
    @Rule
    public WireMockRule wireMockRule = new WireMockRule(8081);

    @Test
    public void notifications() throws IOException {
        String json = new ClassPathResource("notifications/login.notification.json")
                .getContentAsString(StandardCharsets.UTF_8);
        wireMockRule.stubFor(get(urlPathEqualTo("/api/external/notifications"))
                .withBasicAuth("eduid-login", "secret")
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(json)));

        List<Notification> notifications = given()
                .when()
                .accept(ContentType.JSON)
                .queryParam("clientId", ClientId.EDUID_LOGIN.name())
                .get("/myconext/api/notifications/")
                .then()
                .statusCode(200)
                .extract()
                .as(new TypeReference<List<Notification>>() {
                }.getType());

        assertEquals(3, notifications.size());
        Notification notification = notifications.get(0);
        assertEquals(Long.valueOf(23L), notification.getId());
        assertEquals("admin@example.com", notification.getCreator());
        assertEquals(Instant.parse("2026-12-10T23:00:00Z"), notification.getStartAt());
        assertEquals(Instant.parse("2026-12-16T22:59:59Z"), notification.getEndsAt());
        assertEquals("<p><strong>Planned maintenance:</strong> eduID will be <em>unavailable</em> on Sunday between 02:00 and 04:00.</p>\n", notification.getText());
        assertEquals("html", notification.getFormat());
        assertEquals(NotificationType.INFO, notification.getNotificationType());

        wireMockRule.verify(1, getRequestedFor(urlPathEqualTo("/api/external/notifications"))
                .withBasicAuth(new com.github.tomakehurst.wiremock.client.BasicCredentials("eduid-login", "secret")));
    }

    @Test
    public void notificationsUsesCredentialsOfRequestedClient() {
        wireMockRule.stubFor(get(urlPathEqualTo("/api/external/notifications"))
                .withBasicAuth("eduid-mijn", "secret")
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody("[]")));

        given()
                .when()
                .accept(ContentType.JSON)
                .queryParam("clientId", ClientId.EDUID_MIJN.name())
                .get("/myconext/api/notifications/")
                .then()
                .statusCode(200);

        wireMockRule.verify(1, getRequestedFor(urlPathEqualTo("/api/external/notifications"))
                .withBasicAuth(new com.github.tomakehurst.wiremock.client.BasicCredentials("eduid-mijn", "secret")));
    }

    @Test
    public void notificationsUnknownClientId() {
        given()
                .when()
                .accept(ContentType.JSON)
                .queryParam("clientId", "nope")
                .get("/myconext/api/notifications/")
                .then()
                .statusCode(400);

        wireMockRule.verify(0, getRequestedFor(urlPathEqualTo("/api/external/notifications")));
    }
}
