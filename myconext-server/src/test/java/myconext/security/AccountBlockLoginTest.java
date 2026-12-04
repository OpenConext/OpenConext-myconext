package myconext.security;

import io.restassured.http.Cookie;
import io.restassured.response.Response;
import myconext.AbstractIntegrationTest;
import myconext.api.ClientAuthenticationResponse;
import myconext.model.AccountBlock;
import myconext.model.ClientAuthenticationRequest;
import myconext.model.SamlAuthenticationRequest;
import myconext.model.User;
import myconext.repository.AccountBlockRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static io.restassured.RestAssured.given;
import static myconext.security.GuestIdpAuthenticationRequestFilter.GUEST_IDP_REMEMBER_ME_COOKIE_NAME;
import static org.junit.jupiter.api.Assertions.*;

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
                "feature.captcha_enabled=false"
        })
class AccountBlockLoginTest extends AbstractIntegrationTest {

    //The coin:institution_guid of https://manage.surfconext.nl/shibboleth, the RequesterID in authn_request.xml
    private static final String SERVICE_INSTITUTION_GUID = "EC82B820-0A11-E511-80D0-005056956C1A";
    //The coin:institution_guid of https://alpha.surfnet.nl/SURFdropjesSP and of the IdP thkidp
    private static final String OTHER_INSTITUTION_GUID = "8017e83f-bca7-e911-90f2-0050569571ea";

    @Autowired
    private AccountBlockRepository accountBlockRepository;

    @Autowired
    private AccountBlockGuard accountBlockGuard;

    @Test
    void blockedWithExistingSession() throws IOException {
        String cookie = rememberedLogin("steve@example.com");
        User user = userRepository.findOneUserByEmail("steve@example.com");
        block(user, SERVICE_INSTITUTION_GUID);

        Response response = samlAuthnRequestResponse(new Cookie.Builder(GUEST_IDP_REMEMBER_ME_COOKIE_NAME, cookie).build(), null);

        assertBlocked(response);
    }

    @Test
    void notBlockedByOtherInstitution() throws IOException {
        String cookie = rememberedLogin("steve@example.com");
        User user = userRepository.findOneUserByEmail("steve@example.com");
        block(user, OTHER_INSTITUTION_GUID);

        String saml = samlAuthnResponse(samlAuthnRequestResponse(
                new Cookie.Builder(GUEST_IDP_REMEMBER_ME_COOKIE_NAME, cookie).build(), null), Optional.empty());
        assertTrue(saml.contains("steve@example.com<"));
    }

    @Test
    void notBlockedAfterUnblock() throws IOException {
        String cookie = rememberedLogin("steve@example.com");
        User user = userRepository.findOneUserByEmail("steve@example.com");
        block(user, SERVICE_INSTITUTION_GUID);
        assertTrue(accountBlockRepository.unblock(user.getId(), SERVICE_INSTITUTION_GUID, actor(), null));

        String saml = samlAuthnResponse(samlAuthnRequestResponse(
                new Cookie.Builder(GUEST_IDP_REMEMBER_ME_COOKIE_NAME, cookie).build(), null), Optional.empty());
        assertTrue(saml.contains("steve@example.com<"));
    }

    @Test
    void blockedAfterLogin() throws IOException {
        //mdoe exists in users.json, the block is checked at the very end of the login
        User user = userRepository.findOneUserByEmail("mdoe@example.com");
        block(user, SERVICE_INSTITUTION_GUID);

        String authenticationRequestId = samlAuthnRequest();
        ClientAuthenticationResponse magicLinkResponse = oneTimeLoginCodeRequest(
                new ClientAuthenticationRequest(authenticationRequestId, user, false, "response"), HttpMethod.PUT);
        Response response = authenticateMagicLink(magicLinkResponse);
        while (response.getStatusCode() == 302 && !response.getHeader("Location").contains("/blocked/")) {
            response = get302Response(response, Optional.empty());
        }
        String id = assertBlocked(response);
        assertEquals(authenticationRequestId, id);
        //The flow can not be continued
        assertNull(authenticationRequestRepository.findById(id).orElseThrow().getHash());
    }

    @Test
    void blockedServiceNotBlocked() throws IOException {
        String authenticationRequestId = samlAuthnRequest();
        given()
                .when()
                .get("/myconext/api/idp/service/blocked/{id}", authenticationRequestId)
                .then()
                .statusCode(400);
    }

    @Test
    void blockedServiceInstitutionName() {
        SamlAuthenticationRequest samlAuthenticationRequest = new SamlAuthenticationRequest("id", "https://issuer",
                "https://acs", null, "https://alpha.surfnet.nl/SURFdropjesSP", false, false, List.of());
        samlAuthenticationRequest.setServiceName("SURFdropjes");
        samlAuthenticationRequest.setBlockedInstitutionGuid(OTHER_INSTITUTION_GUID);
        String id = authenticationRequestRepository.save(samlAuthenticationRequest).getId();

        Map<String, String> blocked = given()
                .when()
                .get("/myconext/api/idp/service/blocked/{id}", id)
                .as(Map.class);
        assertEquals("SURFdropjes", blocked.get("serviceName"));
        assertEquals("thkidp EN", blocked.get("institutionName"));
    }

    @Test
    void allRequesterIdsAreChecked() {
        User user = userRepository.findOneUserByEmail("mdoe@example.com");
        block(user, OTHER_INSTITUTION_GUID);
        SamlAuthenticationRequest samlAuthenticationRequest = new SamlAuthenticationRequest("id", "https://issuer",
                "https://acs", null, "https://manage.surfconext.nl/shibboleth", false, false, List.of());
        assertTrue(accountBlockGuard.blockingInstitution(user, samlAuthenticationRequest).isEmpty());

        //The second RequesterID belongs to the institution that blocked the user
        samlAuthenticationRequest.setRequesterEntityIds(List.of("https://manage.surfconext.nl/shibboleth",
                "https://alpha.surfnet.nl/SURFdropjesSP"));
        assertEquals(Optional.of(OTHER_INSTITUTION_GUID),
                accountBlockGuard.blockingInstitution(user, samlAuthenticationRequest));
    }

    @Test
    void bothInstitutionGuidsOfAServiceAreChecked() {
        User user = userRepository.findOneUserByEmail("mdoe@example.com");
        //This service has an eduIDInstitutionGuid that differs from its coin:institution_guid
        SamlAuthenticationRequest samlAuthenticationRequest = new SamlAuthenticationRequest("id", "https://issuer",
                "https://acs", null, "google.com/a/rug.nl", false, false, List.of());

        for (String institutionGuid : List.of("5d1c1b3e-7a0f-4c55-9a36-0d3c1f4b8e21", "nice")) {
            block(user, institutionGuid);
            assertEquals(Optional.of(institutionGuid),
                    accountBlockGuard.blockingInstitution(user, samlAuthenticationRequest));
            assertTrue(accountBlockRepository.unblock(user.getId(), institutionGuid, actor(), null));
        }
        assertTrue(accountBlockGuard.blockingInstitution(user, samlAuthenticationRequest).isEmpty());
    }

    private String assertBlocked(Response response) {
        assertEquals(302, response.getStatusCode());
        String location = response.getHeader("Location");
        //Only the login-gui has the page for a blocked account
        assertTrue(location.startsWith("http://localhost:3004/blocked/"), location);
        String id = location.substring(location.lastIndexOf("/") + 1);

        SamlAuthenticationRequest samlAuthenticationRequest = authenticationRequestRepository.findById(id).orElseThrow();
        assertEquals(SERVICE_INSTITUTION_GUID, samlAuthenticationRequest.getBlockedInstitutionGuid());

        Map<String, String> blocked = given()
                .when()
                .get("/myconext/api/idp/service/blocked/{id}", id)
                .as(Map.class);
        assertEquals(samlAuthenticationRequest.getServiceName(), blocked.get("serviceName"));
        //There is no IdP in Manage for the institution of the service
        assertNull(blocked.get("institutionName"));
        return id;
    }

    private String rememberedLogin(String email) throws IOException {
        String authenticationRequestId = samlAuthnRequest();
        User user = user(email, "Steve", "Doe", "en");
        ClientAuthenticationResponse magicLinkResponse = oneTimeLoginCodeRequest(
                new ClientAuthenticationRequest(authenticationRequestId, user, false, "response"), HttpMethod.POST);
        Response response = magicResponse(magicLinkResponse);
        String cookie = response.cookie(GUEST_IDP_REMEMBER_ME_COOKIE_NAME);
        assertNotNull(cookie);
        return cookie;
    }

    private void block(User user, String institutionGuid) {
        assertTrue(accountBlockRepository.block(new AccountBlock(user.getId(), institutionGuid, "example.com",
                "Reason", actor())));
    }

    private static AccountBlock.Actor actor() {
        return new AccountBlock.Actor("actor", "actor@example.com", "Actor");
    }
}
