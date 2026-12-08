package myconext.tiqr;

import io.restassured.common.mapper.TypeRef;
import io.restassured.filter.cookie.CookieFilter;
import io.restassured.http.ContentType;
import io.restassured.http.Headers;
import io.restassured.response.Response;
import myconext.AbstractIntegrationTest;
import myconext.model.ClientAuthenticationRequest;
import myconext.model.SamlAuthenticationRequest;
import myconext.model.User;
import org.apache.commons.io.IOUtils;
import org.junit.Test;
import org.springframework.http.HttpMethod;
import org.springframework.web.util.UriComponents;
import org.springframework.web.util.UriComponentsBuilder;
import tiqr.org.model.*;
import tiqr.org.secure.Challenge;
import tiqr.org.secure.OCRA;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.Charset;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static io.restassured.RestAssured.given;
import static myconext.security.GuestIdpAuthenticationRequestFilter.BROWSER_SESSION_COOKIE_NAME;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.*;

@SuppressWarnings("unchecked")
public class TiqrControllerTest extends AbstractIntegrationTest {

    @Test
    public void enrollmentFlowWithBackupCode() throws IOException {
        SamlAuthenticationRequest samlAuthenticationRequest = doEnrollmment(false);

        //We now should have a initialized registration and can request a backup code
        Map<String, String> results = given()
                .queryParam("hash", samlAuthenticationRequest.getHash())
                .get("/tiqr/generate-backup-code")
                .as(new TypeRef<>() {
                });
        assertEquals(8, results.get("recoveryCode").length());

        Registration registration = registrationRepository.findRegistrationByUserId(samlAuthenticationRequest.getUserId()).get();
        assertEquals(RegistrationStatus.FINALIZED, registration.getStatus());
    }

    @Test
    public void enrollmentFlowWithSMSVerification() throws IOException {
        SamlAuthenticationRequest samlAuthenticationRequest = doEnrollmment(false);

        //We now should have a initialized registration and can request a verification code
        given()
                .queryParam("hash", samlAuthenticationRequest.getHash())
                .body(Map.of("phoneNumber", "0612345678"))
                .contentType(ContentType.JSON)
                .post("/tiqr/send-phone-code")
                .then()
                .statusCode(200);

        User user = userRepository.findById(samlAuthenticationRequest.getUserId()).get();
        String phoneVerification = (String) user.getSurfSecureId().get(SURFSecureID.PHONE_VERIFICATION_CODE);

        given()
                .queryParam("hash", samlAuthenticationRequest.getHash())
                .body(Map.of("phoneVerification", phoneVerification))
                .contentType(ContentType.JSON)
                .post("/tiqr/verify-phone-code")
                .then()
                .statusCode(200);

        Registration registration = registrationRepository.findRegistrationByUserId(samlAuthenticationRequest.getUserId()).get();
        assertEquals(RegistrationStatus.FINALIZED, registration.getStatus());
    }

    @Test
    public void enrollmentFlowForSp() {
        Map<String, String> body = given()
                .when()
                .contentType(ContentType.JSON)
                .get("/tiqr/sp/start-enrollment")
                .body().as(new TypeRef<>() {
                });
        this.doFollowUpEnrollment(body);
    }

    @Test
    public void forbiddenEnrollment() {
        given()
                .when()
                .contentType(ContentType.JSON)
                .get("/tiqr/start-enrollment")
                .then()
                .statusCode(403);
    }

    @Test
    public void spBackupCode() throws IOException {
        doEnrollmment(false);
        Map<String, String> body = given()
                .when()
                .contentType(ContentType.JSON)
                .get("/tiqr/sp/generate-backup-code")
                .body().as(new TypeRef<>() {
                });
        assertTrue(body.containsKey("recoveryCode"));
    }

    @Test
    public void spRegenerateBackupCode() throws IOException {
        CookieFilter cookieFilter = new CookieFilter();
        spStartAuthentication(cookieFilter, true);
        Map<String, String> body = given()
                .when()
                .filter(cookieFilter)
                .contentType(ContentType.JSON)
                .get("/tiqr/sp/re-generate-backup-code")
                .body().as(new TypeRef<>() {
                });
        assertTrue(body.containsKey("recoveryCode"));
    }

    @Test
    public void spSendPhoneCode() throws IOException {
        doEnrollmment(true);

        User user = userRepository.findUserByEmailAndRateLimitedFalse("jdoe@example.com").get();
        Registration registration = registrationRepository.findRegistrationByUserId(user.getId()).get();
        registration.setStatus(RegistrationStatus.INITIALIZED);
        registrationRepository.saveAll(List.of(registration));

        String phoneNumber = "0612345678";
        given()
                .when()
                .contentType(ContentType.JSON)
                .body(Map.of("phoneNumber", phoneNumber))
                .post("/tiqr/sp/send-phone-code")
                .body().as(new TypeRef<>() {
                });
        user = userRepository.findUserByEmailAndRateLimitedFalse("jdoe@example.com").get();
        assertEquals(phoneNumber, user.getSurfSecureId().get(SURFSecureID.PHONE_NUMBER));
    }

    @Test
    public void spVerifyPhoneCode() throws IOException {
        doEnrollmment(true);

        String phoneVerification = "0612345678";

        User user = userRepository.findUserByEmailAndRateLimitedFalse("jdoe@example.com").get();
        user.getSurfSecureId().put(SURFSecureID.PHONE_VERIFICATION_CODE, phoneVerification);
        userRepository.save(user);

        given()
                .when()
                .contentType(ContentType.JSON)
                .body(Map.of("phoneVerification", phoneVerification))
                .post("/tiqr/sp/verify-phone-code")
                .then()
                .statusCode(200);
        user = userRepository.findUserByEmailAndRateLimitedFalse("jdoe@example.com").get();
        assertTrue((Boolean) user.getSurfSecureId().get(SURFSecureID.PHONE_VERIFIED));
    }

    @Test
    public void spVerifyPhoneCodeWrongCode() {
        String phoneVerification = "0612345678";

        User user = userRepository.findUserByEmailAndRateLimitedFalse("jdoe@example.com").get();
        user.getSurfSecureId().put(SURFSecureID.PHONE_VERIFICATION_CODE, phoneVerification);
        userRepository.save(user);

        given()
                .when()
                .contentType(ContentType.JSON)
                .body(Map.of("phoneVerification", "nope"))
                .post("/tiqr/sp/verify-phone-code")
                .then()
                .statusCode(403);
    }

    @Test
    public void spStartAuthentication() throws IOException {
        doEnrollmment(true);

        Map<String, String> body = given()
                .when()
                .contentType(ContentType.JSON)
                .post("/tiqr/sp/start-authentication")
                .body().as(new TypeRef<>() {
                });
        assertTrue(body.containsKey("sessionKey"));
    }

    @Test
    public void spDeactivationCode() {
        User user = userRepository.findUserByEmailAndRateLimitedFalse("jdoe@example.com").get();
        user.getSurfSecureId().put(SURFSecureID.PHONE_NUMBER, "0612345678");
        user.getSurfSecureId().put(SURFSecureID.RATE_LIMIT, 2);
        userRepository.save(user);

        Registration registration = new Registration();
        registration.setStatus(RegistrationStatus.FINALIZED);
        registration.setUserId(user.getId());
        registrationRepository.saveAll(List.of(registration));

        given()
                .when()
                .contentType(ContentType.JSON)
                .get("/tiqr/sp/send-deactivation-phone-code")
                .then()
                .statusCode(200);

        user = userRepository.findUserByEmailAndRateLimitedFalse("jdoe@example.com").get();
        assertFalse(user.getSurfSecureId().containsKey(SURFSecureID.RATE_LIMIT));
        assertTrue(user.getSurfSecureId().containsKey(SURFSecureID.PHONE_VERIFICATION_CODE));
    }

    @Test
    public void spDeactivationCodeForbidden() {
        given()
                .when()
                .contentType(ContentType.JSON)
                .get("/tiqr/sp/send-deactivation-phone-code")
                .then()
                .statusCode(403);
    }

    @Test
    public void spDeactivation() throws IOException {
        doEnrollmment(false);

        User user = userRepository.findUserByEmailAndRateLimitedFalse("jdoe@example.com").get();
        user.getSurfSecureId().put(SURFSecureID.RECOVERY_CODE, "123456");
        user.getSurfSecureId().put(SURFSecureID.RATE_LIMIT, 2);
        userRepository.save(user);

        given()
                .when()
                .contentType(ContentType.JSON)
                .body(Map.of("verificationCode", "123456"))
                .post("/tiqr/sp/deactivate-app")
                .then()
                .statusCode(200);
        user = userRepository.findUserByEmailAndRateLimitedFalse("jdoe@example.com").get();
        assertTrue(user.getSurfSecureId().isEmpty());
    }

    @Test
    public void spDeactivationValidateBody() throws IOException {
        doEnrollmment(false);

        User user = userRepository.findUserByEmailAndRateLimitedFalse("jdoe@example.com").get();
        user.getSurfSecureId().put(SURFSecureID.RECOVERY_CODE, "123456");
        user.getSurfSecureId().put(SURFSecureID.RATE_LIMIT, 2);
        userRepository.save(user);

        given()
                .when()
                .contentType(ContentType.JSON)
                .body(Collections.emptyMap())
                .post("/tiqr/sp/deactivate-app")
                .then()
                .statusCode(400);
    }

    @Test
    public void spDeactivationNoVerificationStep() throws IOException {
        User user = userRepository.findOneUserByEmail("jdoe@example.com");
        user.getSurfSecureId().clear();
        userRepository.save(user);

        doEnrollmment(false);

        given()
                .when()
                .contentType(ContentType.JSON)
                .body(Map.of("verificationCode", "123456"))
                .post("/tiqr/sp/deactivate-app")
                .then()
                .statusCode(400);
    }

    @Test
    public void spDeactivationWrongCode() throws IOException {
        doEnrollmment(false);

        User user = userRepository.findUserByEmailAndRateLimitedFalse("jdoe@example.com").get();
        user.getSurfSecureId().put(SURFSecureID.RECOVERY_CODE, "123456");
        userRepository.save(user);

        given()
                .when()
                .contentType(ContentType.JSON)
                .body(Map.of("verificationCode", "nope"))
                .post("/tiqr/sp/deactivate-app")
                .then()
                .statusCode(403);
    }

    @Test
    public void fetchRegistration() throws IOException {
        doEnrollmment(true);
        Map<String, Object> results = given()
                .when()
                .get("/myconext/api/sp/me")
                .as(new TypeRef<>() {
                });
        Map<String, Object> registration = (Map<String, Object>) results.get("registration");
        assertEquals(RegistrationStatus.FINALIZED.name(), registration.get("status"));
    }

    @Test
    public void startAuthenticationWithRegistrationID() throws Exception {
        doStartAuthentication(true);
    }

    @Test
    public void startAuthenticationBackwardCompatibleWithUserID() throws Exception {
        doStartAuthentication(false);
    }

    private void doStartAuthentication(boolean useRegistrationId) throws Exception {
        SamlAuthenticationRequest samlAuthenticationRequest = doEnrollmment(true);

        Map<String, Object> results = given()
                .body(new TiqrRequest(samlAuthenticationRequest.getId(), "jdoe@example.com"))
                .contentType(ContentType.JSON)
                .post("/tiqr/start-authentication")
                .as(new TypeRef<>() {
                });
        assertNotNull(results.get("qr"));
        assertFalse((Boolean) results.get("tiqrCookiePresent"));

        String sessionKey = (String) results.get("sessionKey");
        Map<String, String> status = given()
                .queryParam("sessionKey", sessionKey)
                .queryParam("id", samlAuthenticationRequest.getId())
                .get("/tiqr/poll-authentication")
                .as(new TypeRef<>() {
                });
        assertEquals(AuthenticationStatus.PENDING.name(), status.get("status"));

        //mock the call from the device to the TiqrController
        Authentication authentication = authenticationRepository.findAuthenticationBySessionKey(sessionKey).get();

        Registration registration = registrationRepository.findRegistrationByUserId(samlAuthenticationRequest.getUserId()).get();
        String decryptedSecret = this.decryptRegistrationSecret(registration.getSecret());
        String ocra = OCRA.generateOCRA(decryptedSecret, authentication.getChallenge(), sessionKey);

        String userId = useRegistrationId ? registration.getId() : samlAuthenticationRequest.getUserId();
        given()
                .contentType(ContentType.URLENC)
                .formParam("sessionKey", sessionKey)
                .formParam("userId", userId)
                .formParam("response", ocra)
                .formParam("language", "en")
                .formParam("operation", "login")
                .formParam("notificationType", "APNS")
                .formParam("notificationAddress", "1234567890")
                .post("/tiqr/authentication")
                .then()
                .statusCode(200)
                .body(equalTo("OK"));

        Map<String, String> newStatus = given()
                .queryParam("sessionKey", sessionKey)
                .queryParam("id", samlAuthenticationRequest.getId())
                .get("/tiqr/poll-authentication")
                .as(new TypeRef<>() {
                });
        assertEquals(AuthenticationStatus.SUCCESS.name(), newStatus.get("status"));

        String hash = newStatus.get("hash");
        given()
                .body(Map.of("hash", hash))
                .contentType(ContentType.JSON)
                .put("/tiqr/remember-me")
                .then()
                .statusCode(200);
        //First one is the rememberme
        given().redirects().follow(false)
                .when()
                .queryParam("h", hash)
                .cookie(BROWSER_SESSION_COOKIE_NAME, "true")
                .get("/saml/guest-idp/magic");
        //second is the actual SAML
        Response response = given().redirects().follow(false)
                .when()
                .queryParam("h", hash)
                .cookie(BROWSER_SESSION_COOKIE_NAME, "true")
                .get("/saml/guest-idp/magic");
        Headers headers = response.getHeaders();
        List<String> cookies = headers.getValues("Set-cookie");
        List.of("TIQR_COOKIE=", "BROWSER_SESSION=true", "TRACKING_DEVICE=", "SESSION=")
                .forEach(s -> assertTrue(cookies.stream().anyMatch(cookie -> cookie.startsWith(s))));

        String html = IOUtils.toString(response.asInputStream(), Charset.defaultCharset());
        Matcher matcher = Pattern.compile("name=\"SAMLResponse\" value=\"(.*?)\"").matcher(html);
        matcher.find();

        String saml = new String(Base64.getDecoder().decode(matcher.group(1)));
        assertTrue(saml.contains("jdoe@example.com"));
    }

    @Test
    public void manualAuthentication() throws Exception {
        SamlAuthenticationRequest samlAuthenticationRequest = doEnrollmment(true);

        Map<String, Object> results = given()
                .body(new TiqrRequest(samlAuthenticationRequest.getId(), "jdoe@example.com"))
                .contentType(ContentType.JSON)
                .post("/tiqr/start-authentication")
                .as(new TypeRef<>() {
                });
        String sessionKey = (String) results.get("sessionKey");
        //mock the call from the device to the TiqrController
        Authentication authentication = authenticationRepository.findAuthenticationBySessionKey(sessionKey).get();

        Registration registration = registrationRepository.findRegistrationByUserId(samlAuthenticationRequest.getUserId()).get();
        registration = registrationRepository.findById(registration.getId()).get();
        String decryptedSecret = this.decryptRegistrationSecret(registration.getSecret());
        String ocra = OCRA.generateOCRA(decryptedSecret, authentication.getChallenge(), sessionKey);

        given()
                .contentType(ContentType.JSON)
                .body(Map.of("sessionKey", sessionKey, "response", ocra))
                .post("/tiqr/manual-response")
                .then()
                .statusCode(200);

        Map<String, String> newStatus = given()
                .queryParam("sessionKey", sessionKey)
                .queryParam("id", samlAuthenticationRequest.getId())
                .get("/tiqr/poll-authentication")
                .as(new TypeRef<>() {
                });
        assertEquals(AuthenticationStatus.SUCCESS.name(), newStatus.get("status"));
    }

    @Test
    public void errorAuthentication() throws Exception {
        SamlAuthenticationRequest samlAuthenticationRequest = doEnrollmment(true);

        Map<String, Object> results = given()
                .body(new TiqrRequest(samlAuthenticationRequest.getId(), "jdoe@example.com"))
                .contentType(ContentType.JSON)
                .post("/tiqr/start-authentication")
                .as(new TypeRef<>() {
                });
        assertNotNull(results.get("qr"));
        assertFalse((Boolean) results.get("tiqrCookiePresent"));

        String sessionKey = (String) results.get("sessionKey");
        Map<String, String> status = given()
                .queryParam("sessionKey", sessionKey)
                .queryParam("id", samlAuthenticationRequest.getId())
                .get("/tiqr/poll-authentication")
                .as(new TypeRef<>() {
                });
        assertEquals(AuthenticationStatus.PENDING.name(), status.get("status"));

        String s = given()
                .contentType(ContentType.URLENC)
                .formParam("sessionKey", sessionKey)
                .formParam("userId", samlAuthenticationRequest.getUserId())
                .formParam("response", "nope")
                .formParam("language", "en")
                .formParam("operation", "login")
                .formParam("notificationType", "APNS")
                .formParam("notificationAddress", "1234567890")
                .post("/tiqr/authentication")
                .asString();
        assertEquals("ERROR", s);

        Map<String, String> newStatus = given()
                .queryParam("sessionKey", sessionKey)
                .queryParam("id", samlAuthenticationRequest.getId())
                .get("/tiqr/poll-authentication")
                .as(new TypeRef<>() {
                });
        assertEquals(AuthenticationStatus.SUSPENDED.name(), newStatus.get("status"));
        //Not blocked yet, so the user can try again now
        long suspendedUntil = Long.parseLong(newStatus.get("suspendedUntil"));
        assertTrue(suspendedUntil <= Instant.now().toEpochMilli());

        s = given()
                .contentType(ContentType.URLENC)
                .formParam("sessionKey", sessionKey)
                .formParam("userId", samlAuthenticationRequest.getUserId())
                .formParam("response", "nope")
                .formParam("language", "en")
                .formParam("operation", "login")
                .formParam("notificationType", "APNS")
                .formParam("notificationAddress", "1234567890")
                .post("/tiqr/authentication")
                .asString();
        assertEquals("ERROR", s);

        newStatus = given()
                .queryParam("sessionKey", sessionKey)
                .queryParam("id", samlAuthenticationRequest.getId())
                .get("/tiqr/poll-authentication")
                .as(new TypeRef<>() {
                });
        assertEquals(AuthenticationStatus.SUSPENDED.name(), newStatus.get("status"));

        //The third failure uses the last attempt of this authentication
        s = appAuthentication(sessionKey, samlAuthenticationRequest.getUserId(), "nope");
        assertEquals("ERROR", s);
        assertEquals(AuthenticationStatus.FAILED.name(), pollStatus(sessionKey, samlAuthenticationRequest.getId()).get("status"));
    }

    /*
     * Port of the reported proof of concept: an anonymous attacker starts authentications for the victim with their
     * own SAML request and guesses the manual response.
     */
    @Test
    public void bruteForceManualResponseIsBlocked() throws Exception {
        SamlAuthenticationRequest victimRequest = doEnrollmment(true);
        String victimUserId = victimRequest.getUserId();
        String attackerRequestId = samlAuthnRequest();

        //First authentication: three wrong guesses, then the authentication is FAILED
        String sessionKey = startAuthentication(attackerRequestId);
        for (int i = 0; i < 3; i++) {
            manualResponse(sessionKey, wrongResponse(sessionKey, victimUserId), 400);
        }
        assertEquals(AuthenticationStatus.FAILED.name(), pollStatus(sessionKey, attackerRequestId).get("status"));
        manualResponse(sessionKey, correctResponse(sessionKey, victimUserId), 400);
        assertEquals(AuthenticationStatus.FAILED.name(), pollStatus(sessionKey, attackerRequestId).get("status"));

        //Second authentication: the fourth consecutive failure blocks the victim
        String nextSessionKey = startAuthentication(attackerRequestId);
        manualResponse(nextSessionKey, wrongResponse(nextSessionKey, victimUserId), 400);
        Registration registration = registrationRepository.findRegistrationByUserId(victimUserId).get();
        assertEquals(4, registration.getConsecutiveFailures());
        assertTrue(registration.getBlockedUntil().isAfter(Instant.now().plusSeconds(50)));

        //Blocked: even the correct response is refused
        manualResponse(nextSessionKey, correctResponse(nextSessionKey, victimUserId), 429);
        Map<String, String> status = pollStatus(nextSessionKey, attackerRequestId);
        assertEquals(AuthenticationStatus.SUSPENDED.name(), status.get("status"));
        assertTrue(Long.parseLong(status.get("suspendedUntil")) > Instant.now().plusSeconds(50).toEpochMilli());
        assertNull(status.get("hash"));

        //A new authentication does not lift the block
        String thirdSessionKey = startAuthentication(attackerRequestId);
        assertEquals(AuthenticationStatus.SUSPENDED.name(), pollStatus(thirdSessionKey, attackerRequestId).get("status"));
        manualResponse(thirdSessionKey, correctResponse(thirdSessionKey, victimUserId), 429);
        assertNotNull(registrationRepository.findRegistrationByUserId(victimUserId).get().getBlockedUntil());
    }

    @Test
    public void concurrentManualResponsesAreLimited() throws Exception {
        SamlAuthenticationRequest samlAuthenticationRequest = doEnrollmment(true);
        String sessionKey = startAuthentication(samlAuthenticationRequest.getId());
        String wrongResponse = wrongResponse(sessionKey, samlAuthenticationRequest.getUserId());

        int threads = 20;
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            futures.add(executor.submit(() -> {
                start.await();
                return given()
                        .contentType(ContentType.JSON)
                        .body(Map.of("sessionKey", sessionKey, "response", wrongResponse))
                        .post("/tiqr/manual-response")
                        .statusCode();
            }));
        }
        start.countDown();
        for (Future<Integer> future : futures) {
            assertNotEquals(200, future.get());
        }
        executor.shutdown();

        Authentication authentication = authenticationRepository.findAuthenticationBySessionKey(sessionKey).get();
        assertEquals(3, authentication.getVerificationAttempts());
        assertEquals(AuthenticationStatus.FAILED, authentication.getStatus());
        assertTrue(registrationRepository.findRegistrationByUserId(samlAuthenticationRequest.getUserId()).get().getConsecutiveFailures() <= 3);
    }

    @Test
    public void appAuthenticationWithOtherUserIdIsRejected() throws Exception {
        SamlAuthenticationRequest samlAuthenticationRequest = doEnrollmment(true);
        String sessionKey = startAuthentication(samlAuthenticationRequest.getId());

        //The attacker posts their own userId to avoid the throttling of the victim
        String s = appAuthentication(sessionKey, "attacker-user-id", correctResponse(sessionKey, samlAuthenticationRequest.getUserId()));
        assertEquals("ERROR", s);
        assertNotEquals(AuthenticationStatus.SUCCESS.name(), pollStatus(sessionKey, samlAuthenticationRequest.getId()).get("status"));
    }

    @Test
    public void successfulAuthenticationOnlyRedeemedOnceByStartingRequest() throws Exception {
        SamlAuthenticationRequest samlAuthenticationRequest = doEnrollmment(true);
        String sessionKey = startAuthentication(samlAuthenticationRequest.getId());
        manualResponse(sessionKey, correctResponse(sessionKey, samlAuthenticationRequest.getUserId()), 200);

        //Another SAML request can not redeem the successful authentication
        String otherRequestId = samlAuthnRequest();
        given()
                .queryParam("sessionKey", sessionKey)
                .queryParam("id", otherRequestId)
                .get("/tiqr/poll-authentication")
                .then()
                .statusCode(403);

        Map<String, String> status = pollStatus(sessionKey, samlAuthenticationRequest.getId());
        assertEquals(AuthenticationStatus.SUCCESS.name(), status.get("status"));
        assertNotNull(status.get("hash"));

        //Only once
        given()
                .queryParam("sessionKey", sessionKey)
                .queryParam("id", samlAuthenticationRequest.getId())
                .get("/tiqr/poll-authentication")
                .then()
                .statusCode(403);
    }

    @Test
    public void retryManualResponseAfterWrongResponse() throws Exception {
        SamlAuthenticationRequest samlAuthenticationRequest = doEnrollmment(true);
        String userId = samlAuthenticationRequest.getUserId();
        String sessionKey = startAuthentication(samlAuthenticationRequest.getId());

        manualResponse(sessionKey, wrongResponse(sessionKey, userId), 400);
        manualResponse(sessionKey, correctResponse(sessionKey, userId), 200);

        assertEquals(AuthenticationStatus.SUCCESS.name(), pollStatus(sessionKey, samlAuthenticationRequest.getId()).get("status"));
        assertEquals(0, registrationRepository.findRegistrationByUserId(userId).get().getConsecutiveFailures());
    }

    private String startAuthentication(String authenticationRequestId) {
        Map<String, Object> results = given()
                .body(new TiqrRequest(authenticationRequestId, "jdoe@example.com"))
                .contentType(ContentType.JSON)
                .post("/tiqr/start-authentication")
                .as(new TypeRef<>() {
                });
        return (String) results.get("sessionKey");
    }

    private void manualResponse(String sessionKey, String response, int expectedStatusCode) {
        given()
                .contentType(ContentType.JSON)
                .body(Map.of("sessionKey", sessionKey, "response", response))
                .post("/tiqr/manual-response")
                .then()
                .statusCode(expectedStatusCode);
    }

    private String appAuthentication(String sessionKey, String userId, String response) {
        return given()
                .contentType(ContentType.URLENC)
                .formParam("sessionKey", sessionKey)
                .formParam("userId", userId)
                .formParam("response", response)
                .formParam("language", "en")
                .formParam("operation", "login")
                .formParam("notificationType", "APNS")
                .formParam("notificationAddress", "1234567890")
                .post("/tiqr/authentication")
                .asString();
    }

    private Map<String, String> pollStatus(String sessionKey, String authenticationRequestId) {
        return given()
                .queryParam("sessionKey", sessionKey)
                .queryParam("id", authenticationRequestId)
                .get("/tiqr/poll-authentication")
                .as(new TypeRef<>() {
                });
    }

    private String correctResponse(String sessionKey, String userId) throws Exception {
        Authentication authentication = authenticationRepository.findAuthenticationBySessionKey(sessionKey).get();
        Registration registration = registrationRepository.findRegistrationByUserId(userId).get();
        String decryptedSecret = this.decryptRegistrationSecret(registration.getSecret());
        return OCRA.generateOCRA(decryptedSecret, authentication.getChallenge(), sessionKey);
    }

    private String wrongResponse(String sessionKey, String userId) throws Exception {
        return String.format("%06d", (Integer.parseInt(correctResponse(sessionKey, userId)) + 1) % 1_000_000);
    }

    @Test
    public void finishEnrollment() {
        Map<String, String> body = given()
                .when()
                .contentType(ContentType.JSON)
                .get("/tiqr/sp/finish-enrollment")
                .body().as(new TypeRef<>() {
                });
        assertTrue(body.containsKey("enrollmentVerificationKey"));
        User user = userRepository.findUserByEmailAndRateLimitedFalse("jdoe@example.com").get();
        assertEquals(body.get("enrollmentVerificationKey"), user.getEnrollmentVerificationKey());
    }

    @Test
    public void startAuthenticationForSP() throws IOException {
        Map<String, String> body = spStartAuthentication(new CookieFilter(), false);
        assertTrue(body.get("qr").startsWith("data:image/png"));
        assertTrue(body.containsKey("sessionKey"));
    }

    @Test
    public void pollAuthenticationStatusForSP() throws IOException {
        Map<String, String> body = spStartAuthentication(new CookieFilter(), false);
        String sessionKey = body.get("sessionKey");
        Map<String, String> status = given()
                .queryParam("sessionKey", sessionKey)
                .get("/tiqr/sp/poll-authentication")
                .as(new TypeRef<>() {
                });
        assertEquals(AuthenticationStatus.PENDING.name(), status.get("status"));
    }

    @Test
    public void startAuthenticationForSPWithoutRegistration() throws IOException {
        given()
                .when()
                .contentType(ContentType.JSON)
                .post("/tiqr/sp/start-authentication")
                .then()
                .statusCode(400);
    }

    @Test
    public void resendPhoneCodeForSp() throws IOException {
        CookieFilter cookieFilter = new CookieFilter();
        spStartAuthentication(cookieFilter, true);
        String phoneNumber = "0612345678";
        given()
                .when()
                .contentType(ContentType.JSON)
                .filter(cookieFilter)
                .body(Map.of("phoneNumber", phoneNumber))
                .post("/tiqr/sp/re-send-phone-code")
                .then()
                .statusCode(200);
        User user = userRepository.findUserByEmailAndRateLimitedFalse("jdoe@example.com").get();
        assertEquals(phoneNumber, user.getSurfSecureId().get(SURFSecureID.NEW_UNVERIFIED_PHONE_NUMBER));
        assertNull(user.getSurfSecureId().get(SURFSecureID.PHONE_NUMBER));
    }

    @Test
    public void verifyPhoneCodeForSp() throws IOException {
        CookieFilter cookieFilter = new CookieFilter();
        spStartAuthentication(cookieFilter, true);
        String phoneNumber = "0612345678";
        given()
                .when()
                .contentType(ContentType.JSON)
                .filter(cookieFilter)
                .body(Map.of("phoneNumber", phoneNumber))
                .post("/tiqr/sp/re-send-phone-code")
                .then()
                .statusCode(200);
        User user = userRepository.findUserByEmailAndRateLimitedFalse("jdoe@example.com").get();
        String phoneVerification = (String) user.getSurfSecureId().get(SURFSecureID.PHONE_VERIFICATION_CODE);

        given()
                .body(Map.of("phoneVerification", phoneVerification))
                .contentType(ContentType.JSON)
                .filter(cookieFilter)
                .post("/tiqr/sp/re-verify-phone-code")
                .then()
                .statusCode(200);

        user = userRepository.findUserByEmailAndRateLimitedFalse("jdoe@example.com").get();
        assertEquals(phoneNumber, user.getSurfSecureId().get(SURFSecureID.PHONE_NUMBER));
        assertNull(user.getSurfSecureId().get(SURFSecureID.RECOVERY_CODE));
    }


    private SamlAuthenticationRequest doEnrollmment(boolean finishRegistration) throws IOException {
        String authenticationRequestId = samlAuthnRequest();
        User user = user("jdoe@example.com");
        ClientAuthenticationRequest magicLinkRequest = new ClientAuthenticationRequest(authenticationRequestId, user, false, "response");
        oneTimeLoginCodeRequest(magicLinkRequest, HttpMethod.PUT);

        SamlAuthenticationRequest samlAuthenticationRequest = authenticationRequestRepository.findById(authenticationRequestId).get();
        Map<String, String> body = given()
                .queryParam("hash", samlAuthenticationRequest.getHash())
                .when()
                .contentType(ContentType.JSON)
                .get("/tiqr/start-enrollment")
                .body().as(new TypeRef<>() {
                });
        doFollowUpEnrollment(body);
        if (finishRegistration) {
            //Fake registration
            Registration registration = registrationRepository.findRegistrationByUserId(samlAuthenticationRequest.getUserId()).get();
            registration.setStatus(RegistrationStatus.FINALIZED);
            registrationRepository.saveAll(Arrays.asList(registration));
        }
        return samlAuthenticationRequest;
    }

    private void doFollowUpEnrollment(Map<String, String> body) {
        String enrollmentKey = body.get("enrollmentKey");
        String metaDataUrl = String.format("http://localhost:8081/tiqr/metadata?enrollment_key=%s", enrollmentKey);
        String url = String.format("https://eduid.nl/tiqrenroll/?metadata=%s", URLEncoder.encode(metaDataUrl, Charset.defaultCharset()));
        assertEquals(url, body.get("url"));
        assertTrue(body.get("qrcode").startsWith("data:image/png;base64,"));

        String enrollmentStatus = given()
                .queryParam("enrollmentKey", enrollmentKey)
                .get("/tiqr/poll-enrollment")
                .as(String.class);
        assertEquals(EnrollmentStatus.INITIALIZED.name(), enrollmentStatus);

        MetaData metaData = given()
                .queryParam("enrollment_key", enrollmentKey)
                .get("/tiqr/metadata")
                .as(MetaData.class);
        assertEquals("John Doe", metaData.getIdentity().getDisplayName());

        enrollmentStatus = given()
                .queryParam("enrollmentKey", enrollmentKey)
                .get("/tiqr/poll-enrollment")
                .as(String.class);
        assertEquals(EnrollmentStatus.RETRIEVED.name(), enrollmentStatus);

        UriComponents uriComponents = UriComponentsBuilder.fromUriString(metaData.getService().getEnrollmentUrl()).build();
        String enrollmentSecret = uriComponents.getQueryParams().getFirst("enrollment_secret");

        String sessionKey = Challenge.generateSessionKey();
        given()
                .queryParam("enrollment_secret", enrollmentSecret)
                .contentType(ContentType.URLENC)
                .formParam("userid", metaData.getIdentity().getIdentifier())
                .formParam("secret", sessionKey)
                .formParam("language", "en")
                .formParam("notificationType", "APNS")
                .formParam("notificationAddress", "1234567890")
                .formParam("version", "2")
                .formParam("operation", "register")
                .post("/tiqr/enrollment")
                .then()
                .statusCode(200);

        enrollmentStatus = given()
                .queryParam("enrollmentKey", enrollmentKey)
                .get("/tiqr/poll-enrollment")
                .as(String.class);
        assertEquals(EnrollmentStatus.PROCESSED.name(), enrollmentStatus);
    }

    private Map<String, String> spStartAuthentication(CookieFilter cookieFilter, boolean finishAuthentication) throws IOException {
        doEnrollmment(true);
        //To start an authentication, we need a valid registration
        Map<String, String> body = given()
                .when()
                .contentType(ContentType.JSON)
                .filter(cookieFilter)
                .post("/tiqr/sp/start-authentication")
                .body()
                .as(new TypeRef<>() {
                });

        if (finishAuthentication) {
            Authentication authentication = authenticationRepository.findAuthenticationBySessionKey(body.get("sessionKey")).get();
            authentication.update(AuthenticationStatus.SUCCESS);
            authenticationRepository.saveAll(List.of(authentication));
        }
        return body;
    }

}
