package myconext.notifications;

import com.fasterxml.jackson.core.type.TypeReference;
import com.github.tomakehurst.wiremock.junit.WireMockRule;
import io.restassured.http.ContentType;
import myconext.AbstractIntegrationTest;
import org.junit.Rule;
import org.junit.Test;

import java.time.Instant;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static io.restassured.RestAssured.given;
import static org.junit.Assert.assertEquals;

/**
 * The feature flag notifications-configuration.enabled is false (the default in application.yml), so the
 * mock notifications from src/main/resources/notifications are returned and the remote API is never called.
 */
public class NotificationsControllerDisabledTest extends AbstractIntegrationTest {

    // Must match notifications-configuration.base_url in application.yml
    @Rule
    public WireMockRule wireMockRule = new WireMockRule(8081);

    @Test
    public void mockNotificationsLogin() {
        assertMockNotifications(ClientId.EDUID_LOGIN, 23L);
    }

    @Test
    public void mockNotificationsMijn() {
        assertMockNotifications(ClientId.EDUID_MIJN, 24L);
    }

    private void assertMockNotifications(ClientId clientId, long expectedId) {
        List<Notification> notifications = given()
                .when()
                .accept(ContentType.JSON)
                .queryParam("clientId", clientId.name())
                .get("/myconext/api/notifications/")
                .then()
                .statusCode(200)
                .extract()
                .as(new TypeReference<List<Notification>>() {
                }.getType());

        assertEquals(3, notifications.size());
        Notification notification = notifications.get(0);
        assertEquals(Long.valueOf(expectedId), notification.getId());
        assertEquals("admin@example.com", notification.getCreator());
        assertEquals(Instant.parse("2026-12-10T23:00:00Z"), notification.getStartAt());
        assertEquals(Instant.parse("2026-12-16T22:59:59Z"), notification.getEndsAt());
        assertEquals("<p><strong>Planned maintenance:</strong> eduID will be <em>unavailable</em> on Sunday between 02:00 and 04:00.</p>\n", notification.getText());
        assertEquals("html", notification.getFormat());
        assertEquals(NotificationType.INFO, notification.getNotificationType());

        wireMockRule.verify(0, anyRequestedFor(anyUrl()));
    }

    @Test
    public void mockNotificationsUnknownClientId() {
        given()
                .when()
                .accept(ContentType.JSON)
                .queryParam("clientId", "nope")
                .get("/myconext/api/notifications/")
                .then()
                .statusCode(400);
    }
}
