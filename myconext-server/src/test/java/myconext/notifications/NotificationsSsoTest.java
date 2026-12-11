package myconext.notifications;

import com.github.tomakehurst.wiremock.junit.WireMockRule;
import io.restassured.http.Cookie;
import io.restassured.response.Response;
import myconext.AbstractIntegrationTest;
import myconext.api.ClientAuthenticationResponse;
import myconext.model.ClientAuthenticationRequest;
import myconext.model.User;
import org.junit.Rule;
import org.junit.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpMethod;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static io.restassured.RestAssured.given;
import static myconext.security.GuestIdpAuthenticationRequestFilter.GUEST_IDP_REMEMBER_ME_COOKIE_NAME;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.Assert.assertTrue;

/**
 * SSO (remember-me) is prevented as long as the user has not dismissed all the outstanding notifications of the
 * eduID login client. The remote notifications API is enabled and served by WireMock.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "mongodb_db=surf_id_test",
                "cron.node-cron-job-responsible=false",
                "email_guessing_sleep_millis=1",
                "sp_entity_id=https://engine.test.surfconext.nl/authentication/sp/metadata",
                "account_metadata_url=https://engine.test.surfconext.nl/authentication/sp/metadata",
                "spring.main.lazy-initialization=true",
                "eduid_api.oidcng_introspection_uri=http://localhost:8098/introspect",
                "cron.service-name-resolver-initial-delay-milliseconds=60000",
                "oidc.base-url=http://localhost:8098/",
                "sso_mfa_duration_seconds=-1000",
                "feature.default_remember_me=True",
                "feature.captcha_enabled=false",
                "notifications-configuration.enabled=true",
                "notifications-configuration.base_url=http://localhost:8089"
        })
public class NotificationsSsoTest extends AbstractIntegrationTest {

    // Must match notifications-configuration.base_url above
    @Rule
    public WireMockRule wireMockRule = new WireMockRule(8089);

    @Test
    public void ssoPreventedWhenNotificationsOutstanding() throws IOException {
        String rememberMe = rememberMeCookieValue();
        stubNotifications();

        Response response = sso(rememberMe, null);

        response.then().statusCode(302).header("Location", startsWith("http://localhost:3004/login/"));
    }

    @Test
    public void ssoPreventedWhenNotificationsPartlyDismissed() throws IOException {
        String rememberMe = rememberMeCookieValue();
        stubNotifications();

        // 25 and 26 are still outstanding. The value is URL encoded, like the browser sends it
        Response response = sso(rememberMe, "%5B23%5D");

        response.then().statusCode(302).header("Location", startsWith("http://localhost:3004/login/"));
    }

    @Test
    public void ssoWhenNotificationsDismissed() throws IOException {
        String rememberMe = rememberMeCookieValue();
        stubNotifications();

        Response response = sso(rememberMe, "%5B23%2C25%2C26%5D");

        assertTrue(samlAuthnResponse(response, Optional.empty()).contains("steve@example.com<"));
    }

    @Test
    public void ssoWhenNoNotifications() throws IOException {
        String rememberMe = rememberMeCookieValue();
        stubFor("[]", 200);

        Response response = sso(rememberMe, null);

        assertTrue(samlAuthnResponse(response, Optional.empty()).contains("steve@example.com<"));
    }

    @Test
    public void ssoWhenNotificationsApiFails() throws IOException {
        String rememberMe = rememberMeCookieValue();
        stubFor("{}", 500);

        Response response = sso(rememberMe, null);

        assertTrue(samlAuthnResponse(response, Optional.empty()).contains("steve@example.com<"));
    }

    private void stubNotifications() throws IOException {
        stubFor(new ClassPathResource("notifications/login.notification.json")
                .getContentAsString(StandardCharsets.UTF_8), 200);
    }

    private void stubFor(String body, int status) {
        wireMockRule.stubFor(get(urlPathEqualTo("/api/external/notifications"))
                .withBasicAuth("eduid-login", "secret")
                .willReturn(aResponse()
                        .withStatus(status)
                        .withHeader("Content-Type", "application/json")
                        .withBody(body)));
    }

    private Response sso(String rememberMe, String dismissedNotifications) throws IOException {
        var request = given().redirects().follow(false)
                .queryParam("SAMLRequest", samlAuthnRequestEncoded(""))
                .cookie(new Cookie.Builder(GUEST_IDP_REMEMBER_ME_COOKIE_NAME, rememberMe).build());
        if (dismissedNotifications != null) {
            request = request.cookie(new Cookie.Builder(NotificationsService.DISMISSED_NOTIFICATIONS_COOKIE_NAME,
                    dismissedNotifications).build());
        }
        return request.when().get("/saml/guest-idp/SSO");
    }

    // Logs in a user, with the default remember me feature, and returns the value of the remember-me cookie
    private String rememberMeCookieValue() throws IOException {
        String authenticationRequestId = samlAuthnRequest();
        User user = user("steve@example.com", "Steve", "Doe", "en");
        ClientAuthenticationRequest clientAuthenticationRequest = new ClientAuthenticationRequest(authenticationRequestId, user, false, "response");
        ClientAuthenticationResponse magicLinkResponse = oneTimeLoginCodeRequest(clientAuthenticationRequest, HttpMethod.POST);
        return magicResponse(magicLinkResponse).cookie(GUEST_IDP_REMEMBER_ME_COOKIE_NAME);
    }
}
