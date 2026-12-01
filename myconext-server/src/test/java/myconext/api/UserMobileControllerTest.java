package myconext.api;

import com.github.tomakehurst.wiremock.junit.WireMockRule;
import io.restassured.common.mapper.TypeRef;
import io.restassured.filter.cookie.CookieFilter;
import io.restassured.http.ContentType;
import jakarta.mail.internet.MimeMessage;
import lombok.SneakyThrows;
import myconext.AbstractMailBoxTest;
import myconext.model.*;
import org.junit.ClassRule;
import org.junit.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static io.restassured.RestAssured.given;
import static org.junit.Assert.*;

public class UserMobileControllerTest extends AbstractMailBoxTest {

    @ClassRule
    public static WireMockRule wireMockRule = new WireMockRule(8098);

    @Test
    @SuppressWarnings("unchecked")
    public void me() throws IOException {
        Map<String, Object> results = given()
                .when()
                .accept(ContentType.JSON)
                .auth().oauth2(opaqueAccessToken(true, "eduid.nl/mobile"))
                .get("/mobile/api/sp/me")
                .as(Map.class);
        assertEquals("jdoe@example.com", results.get("email"));
    }

    @Test
    public void updateUserProfile() throws IOException {
        UpdateUserNameRequest userNameRequest = new UpdateUserNameRequest("Annie", "Anna", "Winters");
        given()
                .when()
                .accept(ContentType.JSON)
                .contentType(ContentType.JSON)
                .auth().oauth2(doOpaqueAccessToken(true, new String[]{"eduid.nl/mobile"}, "introspect_no_linked_accounts"))
                .body(userNameRequest)
                .put("/mobile/api/sp/update")
                .then()
                .statusCode(201);
        User user = userRepository.findUserByEmailAndRateLimitedFalse("mdoe@example.com").get();

        assertEquals(userNameRequest.getChosenName(), user.getChosenName());
        assertEquals(userNameRequest.getGivenName(), user.getGivenName());
        assertEquals(userNameRequest.getFamilyName(), user.getFamilyName());
    }

    @Test
    public void updateUserProfileOldAPI() throws IOException {
        UpdateUserNameRequest userNameRequest = new UpdateUserNameRequest(null, "Anna", null);
        given()
                .when()
                .accept(ContentType.JSON)
                .contentType(ContentType.JSON)
                .auth().oauth2(doOpaqueAccessToken(true, new String[]{"eduid.nl/mobile"}, "introspect_no_linked_accounts"))
                .body(userNameRequest)
                .put("/mobile/api/sp/update")
                .then()
                .statusCode(201);
        User user = userRepository.findUserByEmailAndRateLimitedFalse("mdoe@example.com").get();

        assertEquals(userNameRequest.getGivenName(), user.getChosenName());
    }

    @Test
    public void institutionNames() throws IOException {
        IdentityProvider identityProvider = given()
                .when()
                .accept(ContentType.JSON)
                .contentType(ContentType.JSON)
                .auth().oauth2(opaqueAccessToken(true, "eduid.nl/mobile"))
                .queryParam("schac_home", "rocmn.nl")
                .get("/mobile/api/sp/institution/names")
                .as(IdentityProvider.class);

        assertEquals("ROC Midden Nederland", identityProvider.getName());
        assertEquals("ROC Midden Nederland", identityProvider.getNameNl());
    }

    @Test
    public void createEduID() {
        CreateAccount createAccount = new CreateAccount("kasd.doe@unit.org", "Kasd", "Doe", "mobile.api.client_id");
        given()
                .when()
                .accept(ContentType.JSON)
                .contentType(ContentType.JSON)
                .body(createAccount)
                .post("/mobile/api/idp/create")
                .then()
                .statusCode(201);
        User user = userRepository.findUserByEmailAndRateLimitedFalse(createAccount.getEmail()).get();

        assertEquals(createAccount.getRelyingPartClientId(), user.getEduIDS().get(0).getServices().get(0).getEntityId());
        assertNotNull(user.getEduPersonPrincipalName());

        given().redirects().follow(false)
                .when()
                .accept(ContentType.JSON)
                .contentType(ContentType.JSON)
                .queryParam("h", user.getCreateFromInstitutionKey())
                .get("/mobile/api/create-from-mobile-api")
                .then()
                .statusCode(302)
                .header("Location", "http://localhost:3000/client/mobile/created?new=true");
    }

    @Test
    public void createEduIDInApp() {
        CreateAccount createAccount = new CreateAccount("kasd.doe@unit.org", "Kasd", "Doe", "mobile.api.client_id");
        given()
                .when()
                .accept(ContentType.JSON)
                .contentType(ContentType.JSON)
                .body(createAccount)
                .queryParam("in-app", true)
                .post("/mobile/api/idp/create")
                .then()
                .statusCode(201);
        User user = userRepository.findOneUserByEmail(createAccount.getEmail());

        assertEquals(createAccount.getRelyingPartClientId(), user.getEduIDS().getFirst().getServices().getFirst().getEntityId());
        assertNotNull(user.getEduPersonPrincipalName());

        given().redirects().follow(false)
                .when()
                .accept(ContentType.JSON)
                .contentType(ContentType.JSON)
                .queryParam("h", user.getCreateFromInstitutionKey())
                .get("/mobile/api/create-from-mobile-api/in-app")
                .then()
                .statusCode(302)
                .header("Location", "http://localhost:3000/client/mobile/created?new=true");
    }

    @SneakyThrows
    @Test
    public void createUserControlCodeMobileApi() {
        clearExternalAccounts("jdoe@example.com");
        ControlCode controlCode = new ControlCode("Lee", "Harpers", "01 Mar 1977");
        ControlCode responseControlCode = given()
                .accept(ContentType.JSON)
                .contentType(ContentType.JSON)
                .auth().oauth2(opaqueAccessToken(true, "eduid.nl/mobile"))
                .body(controlCode)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .when()
                .post("/mobile/api/sp/control-code")
                .as(ControlCode.class);
        assertEquals(5, responseControlCode.getCode().length());
        User user = userRepository.findOneUserByEmail("jdoe@example.com");
        assertEquals(user.getControlCode().getCode(), responseControlCode.getCode());

        Map<String, Object> userResponse = given()
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .auth().oauth2(opaqueAccessToken(true, "eduid.nl/mobile"))
                .when()
                .delete("/mobile/api/sp/control-code")
                .as(new TypeRef<>() {
                });
        assertFalse(userResponse.containsKey("controlCode"));

        User userFromDB = userRepository.findOneUserByEmail("jdoe@example.com");
        assertNull(userFromDB.getControlCode());
    }

    @SneakyThrows
    @Test
    public void createEduIDInAppWithOneTimeCodeFlow() {
        CreateAccount createAccount = new CreateAccount("kasd.doe@unit.org", "Kasd", "Doe", "mobile.api.client_id");
        Map<String, Object> result = given()
                .when()
                .accept(ContentType.JSON)
                .contentType(ContentType.JSON)
                .body(createAccount)
                .queryParam("in-app", true)
                .post("/mobile/api/idp/v2/create")
                .as(new TypeRef<>() {
                });

        assertEquals(201, result.get("status"));

        String hash = (String) result.get("hash");
        User user = userRepository.findOneUserByEmail(createAccount.getEmail());

        VerifyOneTimeLoginCode verifyOneTimeLoginCode = new VerifyOneTimeLoginCode(user.getOneTimeLoginCode().getCode());
        verifyOneTimeLoginCode.setHash(hash);

        given()
                .when()
                .accept(ContentType.JSON)
                .contentType(ContentType.JSON)
                .queryParam("hash", hash)
                .get("/mobile/api/idp/v2/resend_code_request")
                .then()
                .statusCode(200);

        List<MimeMessage> mimeMessages = super.mailMessages();
        assertEquals(2, mimeMessages.size());

        //have to sleep some time, otherwise now() < createdAt + delay
        Thread.sleep(1000);

        Map<String, Object> urlMap = given()
                .when()
                .accept(ContentType.JSON)
                .contentType(ContentType.JSON)
                .body(verifyOneTimeLoginCode)
                .queryParam("in-app", true)
                .put("/mobile/api/idp/v2/verify_code_request")
                .as(new TypeRef<>() {
                });
        String url = (String) urlMap.get("url");
        assertTrue(url.startsWith("http://localhost:3000/mobile/api/create-from-mobile-api/in-app?h="));

        user = userRepository.findOneUserByEmail(createAccount.getEmail());
        assertNull(user.getOneTimeLoginCode());

        CookieFilter cookieFilter = new CookieFilter();
        String location = given().redirects().follow(false)
                .when()
                .filter(cookieFilter)
                .accept(ContentType.JSON)
                .contentType(ContentType.JSON)
                .body(createAccount)
                .queryParam("h", hash)
                .get("/mobile/api/create-from-mobile-api/in-app")
                .header("Location");
        assertEquals("http://localhost:3000/client/mobile/created?new=true", location);

        String cookieName = cookieFilter.getCookieStore().getCookies().getFirst().getName();
        assertEquals("SESSION", cookieName);

        User userFromDB = userRepository.findOneUserByEmail(createAccount.getEmail());

        assertFalse(userFromDB.isNewUser());
        assertNull(userFromDB.getCreateFromInstitutionKey());
        assertFalse(userFromDB.isCreateFromInstitutionKeyVerificationPending());
    }

    @Test
    public void createEduIDWithOneTimeCodeFlowCanNotBeFinalizedWithoutVerification() {
        String hash = createEduIDV2("unverified.doe@unit.org");

        assertFinalizeForbidden("/mobile/api/create-from-mobile-api/in-app", "h", hash);
        assertFinalizeForbidden("/mobile/api/create-from-mobile-api", "h", hash);
        assertFinalizeForbidden("/create-from-institution-login", "key", hash);

        User user = userRepository.findOneUserByEmail("unverified.doe@unit.org");
        assertTrue(user.isNewUser());
        assertTrue(user.isCreateFromInstitutionKeyVerificationPending());
        assertEquals(hash, user.getCreateFromInstitutionKey());
    }

    @SneakyThrows
    @Test
    public void createEduIDWithOneTimeCodeFlowCanNotBeFinalizedAfterWrongCode() {
        String hash = createEduIDV2("wrong.code@unit.org");

        VerifyOneTimeLoginCode verifyOneTimeLoginCode = new VerifyOneTimeLoginCode("nope");
        verifyOneTimeLoginCode.setHash(hash);
        //have to sleep some time, otherwise now() < createdAt + delay
        Thread.sleep(1000);
        given()
                .when()
                .accept(ContentType.JSON)
                .contentType(ContentType.JSON)
                .body(verifyOneTimeLoginCode)
                .put("/mobile/api/idp/v2/verify_code_request")
                .then()
                .statusCode(401);

        assertFinalizeForbidden("/mobile/api/create-from-mobile-api/in-app", "h", hash);
    }

    @Test
    public void createEduIDWithOneTimeCodeFlowLegacyUnverifiedUserCanNotBeFinalized() {
        String hash = createEduIDV2("legacy.doe@unit.org");
        //Simulate an account created before the verification-pending flag existed
        User user = userRepository.findOneUserByEmail("legacy.doe@unit.org");
        user.setCreateFromInstitutionKeyVerificationPending(false);
        userRepository.save(user);

        assertFinalizeForbidden("/mobile/api/create-from-mobile-api/in-app", "h", hash);
    }

    @Test
    public void resendCodeMailMobileExpired() {
        String hash = createEduIDV2("expired.resend@unit.org");
        //Simulate the expired branch of verify_code_request, which removes the one-time code
        User user = userRepository.findOneUserByEmail("expired.resend@unit.org");
        user.setOneTimeLoginCode(null);
        userRepository.save(user);

        given()
                .when()
                .queryParam("hash", hash)
                .get("/mobile/api/idp/v2/resend_code_request")
                .then()
                .statusCode(400);
    }

    @SneakyThrows
    @Test
    public void resendCodeMailMobileAfterRateLimit() {
        String hash = createEduIDV2("ratelimited.resend@unit.org");
        //Simulate the rate-limit branch of verify_code_request, which ends the one-time code
        User user = userRepository.findOneUserByEmail("ratelimited.resend@unit.org");
        user.endOneTimeLoginCode();
        userRepository.save(user);
        greenMail.purgeEmailFromAllMailboxes();

        given()
                .when()
                .queryParam("hash", hash)
                .get("/mobile/api/idp/v2/resend_code_request")
                .then()
                .statusCode(403);
        assertEquals(0, greenMail.getReceivedMessages().length);
    }

    private String createEduIDV2(String email) {
        CreateAccount createAccount = new CreateAccount(email, "Kasd", "Doe", "mobile.api.client_id");
        Map<String, Object> result = given()
                .when()
                .accept(ContentType.JSON)
                .contentType(ContentType.JSON)
                .body(createAccount)
                .post("/mobile/api/idp/v2/create")
                .as(new TypeRef<>() {
                });
        assertEquals(201, result.get("status"));
        return (String) result.get("hash");
    }

    private void assertFinalizeForbidden(String path, String paramName, String hash) {
        CookieFilter cookieFilter = new CookieFilter();
        given().redirects().follow(false)
                .when()
                .filter(cookieFilter)
                .queryParam(paramName, hash)
                .get(path)
                .then()
                .statusCode(403);
        assertTrue(cookieFilter.getCookieStore().getCookies().stream()
                .noneMatch(cookie -> cookie.getName().equals("SESSION") || cookie.getName().equals("username")));
    }

    // Destructive action does not require second factor confirmation when using the mobile app
    @Test
    public void deleteUser() throws IOException {
        Map<String, Object> results = given()
                .when()
                .accept(ContentType.JSON)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .auth().oauth2(opaqueAccessToken(true, "eduid.nl/mobile"))
                .delete("/mobile/api/sp/delete")
                .as(new TypeRef<>() {
                });
        assertEquals(200, results.get("status"));

        Optional<User> optionalUser = userRepository.findUserByEmailAndRateLimitedFalse("jdoe@example.com");
        assertFalse(optionalUser.isPresent());
    }

    // Destructive action does not require second factor confirmation when using the mobile app
    @Test
    public void removeUserLinkedAccounts() throws IOException {
        User user = userRepository.findOneUserByEmail("jdoe@example.com");
        LinkedAccount linkedAccount = user.getLinkedAccounts().getFirst();
        UpdateLinkedAccountRequest updateLinkedAccountRequest = new UpdateLinkedAccountRequest(
                linkedAccount.getEduPersonPrincipalName(), null, false, null, "nope");

        given()
                .when()
                .accept(ContentType.JSON)
                .contentType(ContentType.JSON)
                .auth().oauth2(opaqueAccessToken(true, "eduid.nl/mobile"))
                .body(updateLinkedAccountRequest)
                .put("/mobile/api/sp/institution")
                .then()
                .statusCode(200);

        User userFromDB = userRepository.findOneUserByEmail("jdoe@example.com");

        assertEquals(1, userFromDB.getLinkedAccounts().size());
    }

    // Destructive action does not require second factor confirmation when using the mobile app
    @Test
    public void removeUserService() throws IOException {
        String entityId = "http://mock-sp";

        given()
                .when()
                .accept(ContentType.JSON)
                .contentType(ContentType.JSON)
                .auth().oauth2(opaqueAccessToken(true, "eduid.nl/mobile"))
                .body(new DeleteService(entityId, new ArrayList<>()))
                .put("/mobile/api/sp/service")
                .then()
                .statusCode(200);

        User userFromDB = userRepository.findOneUserByEmail("jdoe@example.com");

        assertFalse(userFromDB.getEduIDS().stream()
                .anyMatch(eduID -> eduID.getServices().stream()
                        .anyMatch(service -> entityId.equals(service.getEntityId()))));
        //The eduID for the deleted service is kept - with an empty services list - as it has an institutionGuid
        assertEquals(2, userFromDB.getEduIDS().size());
        assertTrue(userFromDB.getEduIDS().stream()
                .anyMatch(eduID -> eduID.getServices().isEmpty() && StringUtils.hasText(eduID.getServiceInstutionGuid())));
    }

}
