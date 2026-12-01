package myconext.api;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.github.tomakehurst.wiremock.junit.WireMockRule;
import io.restassured.common.mapper.TypeRef;
import io.restassured.filter.cookie.CookieFilter;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import lombok.SneakyThrows;
import myconext.AbstractIntegrationTest;
import myconext.model.*;
import org.junit.Rule;
import org.junit.Test;
import org.junit.Before;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.Charset;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static io.restassured.RestAssured.given;
import static myconext.api.AccountLinkerController.parseAffiliations;
import static myconext.security.GuestIdpAuthenticationRequestFilter.BROWSER_SESSION_COOKIE_NAME;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class AccountLinkerControllerTest extends AbstractIntegrationTest {

    @Autowired
    private AccountLinkerController accountLinkerController;

    @Autowired
    private LoginController loginController;

    @Rule
    public WireMockRule wireMockRule = new WireMockRule(8098);

    @Before
    public void resetCreateFromInstitutionReturnUrlAllowList() {
        ReflectionTestUtils.setField(accountLinkerController, "createFromInstitutionAllowedReturnDomains", List.of());
        ReflectionTestUtils.setField(loginController, "createFromInstitutionAllowedReturnDomains", List.of());
    }

    @Test
    public void linkAccountRedirect() throws IOException {
        Response response = samlAuthnRequestResponseWithLoa(null, null, "");
        String authenticationRequestId = extractAuthenticationRequestIdFromAuthnResponse(response);
        //This ensures the user is tied to the authnRequest
        ClientAuthenticationRequest clientAuthenticationRequest = new ClientAuthenticationRequest(authenticationRequestId, user("mdoe@example.com"), false, "response");

        given().when()
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .body(clientAuthenticationRequest)
                .put("/myconext/api/idp/generate_code_request")
                .then()
                .statusCode(HttpStatus.CREATED.value());
        //Binding a user is not enough, the user must have authenticated
        authenticateMagicLink(new ClientAuthenticationResponse(authenticationRequestId, null));

        String location = given().redirects().follow(false)
                .when()
                .contentType(ContentType.JSON)
                .get("/myconext/api/idp/oidc/account/" + authenticationRequestId)
                .getHeader("Location");
        assertTrue(location.startsWith("http://localhost:8098/oidc/authorize?" +
                "scope=openid&" +
                "response_type=code&" +
                "redirect_uri=http://localhost:8081/myconext/api/idp/oidc/redirect&" +
                "state="));
    }

    @Test
    public void linkAccountRedirectNotAuthenticated() throws IOException {
        Response response = samlAuthnRequestResponseWithLoa(null, null, "");
        String authenticationRequestId = extractAuthenticationRequestIdFromAuthnResponse(response);
        //Attacker binds the victim to the request without verifying any code / password
        ClientAuthenticationRequest clientAuthenticationRequest = new ClientAuthenticationRequest(authenticationRequestId, user("mdoe@example.com"), false, "response");
        oneTimeLoginCodeRequest(clientAuthenticationRequest, HttpMethod.PUT).response.statusCode(HttpStatus.CREATED.value());

        String location = given().redirects().follow(false)
                .when()
                .get("/myconext/api/idp/oidc/account/" + authenticationRequestId)
                .getHeader("Location");
        assertTrue(location.endsWith("expired"));
    }

    @Test
    public void idpVerifyLinkNotAuthenticated() throws IOException {
        ClientAuthenticationResponse magicLinkResponse = oneTimeLoginCodeRequest(user("jdoe@example.com"), HttpMethod.PUT);

        String location = given().redirects().follow(false)
                .when()
                .queryParam("idpScoping", IdpScoping.eherkenning)
                .pathParam("id", magicLinkResponse.authenticationRequestId)
                .get("/myconext/api/idp/verify/link/{id}")
                .header("Location");
        assertTrue(location.endsWith("expired"));
    }

    @Test
    public void linkAccountRedirectExpired() throws IOException {
        String location = given().redirects().follow(false)
                .when()
                .contentType(ContentType.JSON)
                .get("/myconext/api/idp/oidc/account/nope")
                .getHeader("Location");
        assertTrue(location.endsWith("expired"));
    }

    @Test
    public void redirect() throws IOException {
        User userPre = userRepository.findOneUserByEmail("mdoe@example.com");
        assertEquals(0, userPre.getLinkedAccounts().size());

        String eppn = "some@institute.nl";

        Map<Object, Object> body = new HashMap<>();
        body.put("eduperson_principal_name", eppn);
        body.put("schac_home_organization", "mock.idp");

        User user = doRedirect(body);
        LinkedAccount linkedAccount = user.getLinkedAccounts().get(0);

        assertEquals(eppn, linkedAccount.getEduPersonPrincipalName());
        assertEquals("mock.idp", linkedAccount.getInstitutionIdentifier());

        //second time the institution identifier is updated from the surf-crm-id
        body.put("surf-crm-id", "12345678");
        user = doRedirect(body);
        linkedAccount = user.getLinkedAccounts().get(0);

        assertEquals("12345678", linkedAccount.getInstitutionIdentifier());
        assertEquals("affiliate@mock.idp", linkedAccount.getEduPersonAffiliations().get(0));

        //this time the redirect is not allowed as of eppn-already-linked (see test/resources/users.json)
        body.put("eduperson_principal_name", "1234567890@surfguest.nl");
        String authenticationRequestId = samlAuthnRequest();
        doRedirectResult(body, authenticationRequestId,
                "http://localhost:3000/eppn-already-linked/");
    }

    @Test
    public void redirectAttributeMissing() throws IOException {
        User userPre = userRepository.findOneUserByEmail("mdoe@example.com");
        assertEquals(0, userPre.getLinkedAccounts().size());

        Map<Object, Object> body = new HashMap<>();
        body.put("schac_home_organization", "mock.idp");

        String authenticationRequestId = samlAuthnRequest();
        User user = doRedirectResult(body, authenticationRequestId,
                "http://localhost:3000/attribute-missing/");
        assertTrue(user.getLinkedAccounts().isEmpty());

    }

    @Test
    public void redirectWrongUser() throws IOException {
        String authenticationRequestId = samlAuthnRequest();
        ClientAuthenticationRequest clientAuthenticationRequest = new ClientAuthenticationRequest(authenticationRequestId, user("mdoe@example.com"), false, "response");
        given().when()
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .body(clientAuthenticationRequest)
                .put("/myconext/api/idp/generate_code_request")
                .then()
                .statusCode(HttpStatus.CREATED.value());
        markUserAuthenticated(authenticationRequestId);
        given().redirects().follow(false)
                .when()
                .queryParam("code", "123456")
                .queryParam("state", String.format("id=%s&state=%s", authenticationRequestId, "nope"))
                .contentType(ContentType.JSON)
                .get("/myconext/api/idp/oidc/redirect")
                .then()
                .statusCode(403);

    }

    @Test
    public void redirectWithValidateNames() throws IOException {
        Map<Object, Object> body = new HashMap<>();
        body.put("eduperson_principal_name", "some@institute.nl");
        body.put("schac_home_organization", "mock.idp");
        body.put("given_name", "Roger");
        body.put("family_name", "Johnson");

        String authnContext = readFile("request_authn_context_validated_name.xml");

        User user = doRedirect(body, authnContext, "http://localhost:8081/saml/guest-idp/magic?h");
        LinkedAccount linkedAccount = user.getLinkedAccounts().get(0);

        assertEquals("Roger", linkedAccount.getGivenName());
        assertEquals("Johnson", linkedAccount.getFamilyName());
    }

    @Test
    public void redirectWithoutValidateNames() throws IOException {
        Map<Object, Object> body = new HashMap<>();
        body.put("eduperson_principal_name", "some@institute.nl");
        body.put("schac_home_organization", "mock.idp");

        String authnContext = readFile("request_authn_context_validated_name.xml");

        doRedirect(body, authnContext, "http://localhost:3000/valid-name-missing/");
    }

    @Test
    public void redirectWithAffiliationStudent() throws IOException {
        Map<Object, Object> body = new HashMap<>();
        body.put("eduperson_principal_name", "some@institute.nl");
        body.put("schac_home_organization", "mock.idp");

        String authnContext = readFile("request_authn_context_affiliation_student.xml");

        doRedirect(body, authnContext, "http://localhost:3000/affiliation-missing");
    }

    @Test
    public void redirectWithAffiliations() throws IOException {
        String eppn = "some@institute.nl";

        Map<Object, Object> body = new HashMap<>();
        body.put("eduperson_principal_name", eppn);
        body.put("schac_home_organization", "mock.idp");
        body.put("eduperson_affiliation", Arrays.asList("student", "faculty"));

        User user = doRedirect(body);
        LinkedAccount linkedAccount = user.getLinkedAccounts().get(0);
        assertEquals(Stream.of("student@mock.idp", "faculty@mock.idp").sorted().collect(Collectors.toList()),
                linkedAccount.getEduPersonAffiliations().stream().sorted().collect(Collectors.toList()));
    }

    @Test
    public void redirectWithExistingEppn() throws IOException {
        User jdoe = userRepository.findOneUserByEmail("jdoe@example.com");
        String eppn = jdoe.getLinkedAccounts().get(0).getEduPersonPrincipalName();

        Map<Object, Object> userInfo = new HashMap<>();
        userInfo.put("eduperson_principal_name", eppn);
        userInfo.put("schac_home_organization", "mock.idp");

        String authenticationRequestId = samlAuthnRequest();
        User user = doRedirectResult(userInfo, authenticationRequestId,
                "http://localhost:3000/eppn-already-linked/");
        assertEquals(0, user.getLinkedAccounts().size());
    }

    @Test
    public void redirectWithExistingSubjectId() throws IOException {
        User jdoe = userRepository.findOneUserByEmail("jdoe@example.com");
        String subjectId = jdoe.getLinkedAccounts().get(0).getSubjectId();

        Map<Object, Object> userInfo = new HashMap<>();
        userInfo.put("subject_id", subjectId);
        userInfo.put("schac_home_organization", "mock.idp");

        String authenticationRequestId = samlAuthnRequest();
        User user = doRedirectResult(userInfo, authenticationRequestId,
                "http://localhost:3000/eppn-already-linked/");
        assertEquals(0, user.getLinkedAccounts().size());
    }

    private User doRedirect(Map<Object, Object> userInfo) throws IOException {
        String authenticationRequestId = samlAuthnRequest();
        return doRedirectResult(userInfo, authenticationRequestId,
                "http://localhost:8081/saml/guest-idp/magic?h=");
    }

    private User doRedirect(Map<Object, Object> userInfo, String loaContext, String expectedLocation) throws IOException {
        Response response = samlAuthnRequestResponseWithLoa(null, null, loaContext);
        String authenticationRequestId = extractAuthenticationRequestIdFromAuthnResponse(response);
        return doRedirectResult(userInfo, authenticationRequestId, expectedLocation);
    }

    private User doRedirectResult(Map<Object, Object> userInfo, String authenticationRequestId, String expectedLocation) throws JsonProcessingException {
        //This ensures the user is tied to the authnRequest
        ClientAuthenticationRequest clientAuthenticationRequest = new ClientAuthenticationRequest(authenticationRequestId, user("mdoe@example.com"), false, "response");
        given().when()
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .body(clientAuthenticationRequest)
                .put("/myconext/api/idp/generate_code_request")
                .then()
                .statusCode(HttpStatus.CREATED.value());
        markUserAuthenticated(authenticationRequestId);
        stubForTokenUserInfo(userInfo);
        String location = given().redirects().follow(false)
                .when()
                .queryParam("code", "123456")
                .queryParam("state", stateParameterIdP(authenticationRequestId))
                .contentType(ContentType.JSON)
                .get("/myconext/api/idp/oidc/redirect")
                .getHeader("Location");
        assertTrue(location, location.startsWith(expectedLocation));

        return userRepository.findOneUserByEmail("mdoe@example.com");
    }

    private void markUserAuthenticated(String authenticationRequestId) {
        //Simulates a completed login (code / password / passkey / app) of the bound user
        SamlAuthenticationRequest samlAuthenticationRequest = authenticationRequestRepository.findById(authenticationRequestId).get();
        samlAuthenticationRequest.markUserAuthenticated();
        authenticationRequestRepository.save(samlAuthenticationRequest);
    }

    @Test
    public void redirectNotAuthenticatedAuthnRequest() throws IOException {
        String authenticationRequestId = samlAuthnRequest();
        ClientAuthenticationRequest clientAuthenticationRequest = new ClientAuthenticationRequest(authenticationRequestId, user("mdoe@example.com"), false, "response");
        oneTimeLoginCodeRequest(clientAuthenticationRequest, HttpMethod.PUT).response.statusCode(HttpStatus.CREATED.value());
        stubForTokenUserInfo(new HashMap<Object, Object>(Map.of("eduperson_principal_name", "some@institute.nl", "schac_home_organization", "mock.idp")));

        String location = given().redirects().follow(false)
                .when()
                .queryParam("code", "123456")
                .queryParam("state", stateParameterIdP(authenticationRequestId))
                .get("/myconext/api/idp/oidc/redirect")
                .getHeader("Location");
        assertEquals("http://localhost:3000/expired", location);
        assertEquals(0, userRepository.findOneUserByEmail("mdoe@example.com").getLinkedAccounts().size());
    }

    @Test
    public void redirectExpiredAuthnRequest() throws IOException {
        String location = given().redirects().follow(false)
                .when()
                .queryParam("code", "123456")
                .queryParam("state", stateParameterIdP("nope"))
                .contentType(ContentType.JSON)
                .get("/myconext/api/idp/oidc/redirect")
                .getHeader("Location");
        assertEquals("http://localhost:3000/expired", location);
    }

    @Test
    public void spOidcLink() {
        Map res = given()
                .when()
                .get("/myconext/api/sp/oidc/link")
                .as(Map.class);
        assertTrue(((String) res.get("url")).startsWith("http://localhost:8098/oidc/authorize?" +
                "scope=openid&" +
                "response_type=code&" +
                "redirect_uri=http://localhost:8081/myconext/api/sp/oidc/redirect"));
    }

    @Test
    public void spFlowRedirectWrongUser() throws IOException {
        given().redirects().follow(false)
                .when()
                .queryParam("code", "123456")
                .queryParam("state", passwordEncoder.encode("nope"))
                .contentType(ContentType.JSON)
                .get("/myconext/api/sp/oidc/redirect")
                .then().statusCode(403);
    }

    @Test
    public void spFlowRedirectForgedUidHash() throws IOException {
        //The old scheme: an unkeyed BCrypt hash of the (learnable) uid must no longer be accepted
        given().redirects().follow(false)
                .when()
                .queryParam("code", "123456")
                .queryParam("state", passwordEncoder.encode("1234567890"))
                .contentType(ContentType.JSON)
                .get("/myconext/api/sp/oidc/redirect")
                .then().statusCode(403);
    }

    @Test
    public void spFlowRedirectStateOfOtherUser() throws IOException {
        given().redirects().follow(false)
                .when()
                .queryParam("code", "123456")
                .queryParam("state", linkState("mdoe@example.com"))
                .contentType(ContentType.JSON)
                .get("/myconext/api/sp/oidc/redirect")
                .then().statusCode(403);
    }

    @Test
    public void spFlowRedirectReplay() throws IOException {
        Map<Object, Object> userInfo = new HashMap<>();
        userInfo.put("eduperson_principal_name", "some@institute.nl");
        userInfo.put("schac_home_organization", "mock.idp");
        stubForTokenUserInfo(userInfo);

        String state = linkState("jdoe@example.com");
        given().redirects().follow(false)
                .when()
                .queryParam("code", "123456")
                .queryParam("state", state)
                .contentType(ContentType.JSON)
                .get("/myconext/api/sp/oidc/redirect")
                .then().statusCode(302);
        given().redirects().follow(false)
                .when()
                .queryParam("code", "123456")
                .queryParam("state", state)
                .contentType(ContentType.JSON)
                .get("/myconext/api/sp/oidc/redirect")
                .then().statusCode(403);
    }

    @Test
    public void spFlowRedirect() throws IOException {
        String eppn = "some@institute.nl";

        Map<Object, Object> userInfo = new HashMap<>();
        userInfo.put("eduperson_principal_name", eppn);
        userInfo.put("schac_home_organization", "mock.idp");

        stubForTokenUserInfo(userInfo);

        String location = given().redirects().follow(false)
                .when()
                .queryParam("code", "123456")
                .queryParam("state", linkState("jdoe@example.com"))
                .contentType(ContentType.JSON)
                .get("/myconext/api/sp/oidc/redirect")
                .getHeader("Location");
        assertEquals("http://localhost:3001/personal?institution=some%40institute.nl", location);

        User user = userRepository.findOneUserByEmail("jdoe@example.com");
        assertEquals(3, user.getLinkedAccounts().size());
    }

    @Test
    public void parseUserAffiliations() {
        //No schachome
        assertEquals(0, parseAffiliations(new HashMap<>(), "").size());
        //No affiliations
        assertEquals(Collections.singletonList("affiliate@example.com"), parseAffiliations(new HashMap<>(), "example.com"));
        //Duplicate affiliations
        Map<String, Object> idpAttributes = new HashMap<>();
        idpAttributes.put("eduperson_affiliation", Collections.singletonList("student"));
        idpAttributes.put("eduperson_scoped_affiliation", Collections.singletonList("student@example.com"));
        assertEquals(Collections.singletonList("student@example.com"), parseAffiliations(idpAttributes, "example.com"));
        ///Added affiliations
        idpAttributes = new HashMap<>();
        idpAttributes.put("eduperson_affiliation", Arrays.asList("student", "some"));
        idpAttributes.put("eduperson_scoped_affiliation", Collections.singletonList("value@example.com"));
        assertEquals(Stream.of("some@example.com", "student@example.com", "value@example.com").sorted().collect(Collectors.toList()),
                parseAffiliations(idpAttributes, "example.com").stream().sorted().collect(Collectors.toList()));
    }

    @Test
    public void createFromInstitution() {
        Map<String, String> results = given().redirects().follow(false)
                .when()
                .contentType(ContentType.JSON)
                .get("/myconext/api/sp/create-from-institution")
                .as(new TypeRef<>() {
                });

        assertTrue(results.get("url").startsWith("http://localhost:8098/oidc/authorize?" +
                "scope=openid&" +
                "response_type=code&" +
                "redirect_uri=http://localhost:8081/myconext/api/sp/create-from-institution/oidc-redirect&state="));
    }

    @Test
    public void createFromInstitutionForwardsValidLoginHint() {
        Map<String, String> results = given().redirects().follow(false)
                .when()
                .contentType(ContentType.JSON)
                .queryParam("login_hint", "urn:thki:sid:idp2")
                .get("/myconext/api/sp/create-from-institution")
                .as(new TypeRef<>() {
                });

        assertTrue(results.get("url").contains("login_hint=urn%3Athki%3Asid%3Aidp2"));
    }

    @Test
    public void createFromInstitutionEncodesLoginHint() {
        Map<String, String> results = given().redirects().follow(false)
                .when()
                .contentType(ContentType.JSON)
                .queryParam("login_hint", "http://adfs3host.proxy.rocmn.nl/adfs/services/trust")
                .get("/myconext/api/sp/create-from-institution")
                .as(new TypeRef<>() {
                });

        assertTrue(results.get("url").contains("login_hint=http%3A%2F%2Fadfs3host.proxy.rocmn.nl%2Fadfs%2Fservices%2Ftrust"));
    }

    @Test
    public void createFromInstitutionIgnoresUnknownLoginHint() {
        Map<String, String> results = given().redirects().follow(false)
                .when()
                .contentType(ContentType.JSON)
                .queryParam("login_hint", "https://unknown-idp.example.org/saml")
                .get("/myconext/api/sp/create-from-institution")
                .as(new TypeRef<>() {
                });

        assertFalse(results.get("url").contains("login_hint"));
    }

    @Test
    public void createFromInstitutionIgnoresEmptyLoginHint() {
        Map<String, String> results = given().redirects().follow(false)
                .when()
                .contentType(ContentType.JSON)
                .queryParam("login_hint", "")
                .get("/myconext/api/sp/create-from-institution")
                .as(new TypeRef<>() {
                });

        assertFalse(results.get("url").contains("login_hint"));
    }

    @Test
    public void createFromInstitutionIgnoresMalformedLoginHint() {
        Map<String, String> results = given().redirects().follow(false)
                .when()
                .contentType(ContentType.JSON)
                .queryParam("login_hint", "not a valid entityID")
                .get("/myconext/api/sp/create-from-institution")
                .as(new TypeRef<>() {
                });

        assertFalse(results.get("url").contains("login_hint"));
    }

    @Test
    public void createFromInstitutionIgnoresReturnToWhenFeatureEnabled() {
        given().redirects().follow(false)
                .when()
                .contentType(ContentType.JSON)
                .queryParam("return_to", "https://bogus.xyz")
                .get("/myconext/api/sp/create-from-institution")
                .then()
                .statusCode(200);
    }

    @Test
    public void createFromInstitutionAcceptsAllowedReturnToSubdomain() {
        ReflectionTestUtils.setField(accountLinkerController, "createFromInstitutionAllowedReturnDomains", List.of("myuniversity.nl"));

        Map<String, String> results = given().redirects().follow(false)
                .when()
                .contentType(ContentType.JSON)
                .queryParam("return_to", "https://sitte.myuniversity.nl/landing?true")
                .get("/myconext/api/sp/create-from-institution")
                .as(new TypeRef<>() {
                });

        assertTrue(results.get("url").contains("redirect_uri=http://localhost:8081/myconext/api/sp/create-from-institution/oidc-redirect"));
    }

    @Test
    public void spCreateFromInstitutionRedirectNoSession() {
        given().redirects().follow(false)
                .when()
                .queryParam("code", "123456")
                .queryParam("state", "state")
                .contentType(ContentType.JSON)
                .get("/myconext/api/sp/create-from-institution/oidc-redirect")
                .then()
                .statusCode(403);
    }

    @Test
    public void spCreateFromInstitutionRedirectNoSessionWrongState() {
        CookieFilter cookieFilter = new CookieFilter();
        given().redirects().follow(false)
                .filter(cookieFilter)
                .when()
                .contentType(ContentType.JSON)
                .get("/myconext/api/sp/create-from-institution")
                .then()
                .statusCode(200);
        given().redirects().follow(false)
                .filter(cookieFilter)
                .when()
                .queryParam("code", "123456")
                .queryParam("state", "state")
                .contentType(ContentType.JSON)
                .get("/myconext/api/sp/create-from-institution/oidc-redirect")
                .then()
                .statusCode(403);
    }

    @Test
    public void spCreateFromInstitutionRedirectEppnExists() throws JsonProcessingException {
        CookieFilter cookieFilter = new CookieFilter();
        Map<String, String> results = given()
                .filter(cookieFilter)
                .when()
                .contentType(ContentType.JSON)
                .get("/myconext/api/sp/create-from-institution")
                .as(new TypeRef<>() {
                });
        String state = UriComponentsBuilder.fromUriString(results.get("url")).build().getQueryParams().getFirst("state");

        Map<Object, Object> userInfo = Map.of(
                "eduperson_principal_name", "1234567890@surfguest.nl"
        );

        stubForTokenUserInfo(userInfo);

        String location = given().redirects().follow(false)
                .filter(cookieFilter)
                .when()
                .queryParam("code", "123456")
                .queryParam("state", state)
                .contentType(ContentType.JSON)
                .get("/myconext/api/sp/create-from-institution/oidc-redirect")
                .getHeader("Location");
        assertEquals("http://localhost:3001/create-from-institution/eppn-already-linked?fromInstitution=true&email=jdoe%40example.com",
                location);
    }

    @Test
    public void spCreateFromInstitutionRedirectMissingAttributes() throws JsonProcessingException {
        CookieFilter cookieFilter = new CookieFilter();
        Map<String, String> results = given()
                .filter(cookieFilter)
                .when()
                .contentType(ContentType.JSON)
                .get("/myconext/api/sp/create-from-institution")
                .as(new TypeRef<>() {
                });
        String state = UriComponentsBuilder.fromUriString(results.get("url")).build().getQueryParams().getFirst("state");

        Map<Object, Object> userInfo = Map.of();
        stubForTokenUserInfo(userInfo);

        String location = given().redirects().follow(false)
                .filter(cookieFilter)
                .when()
                .queryParam("code", "123456")
                .queryParam("state", state)
                .contentType(ContentType.JSON)
                .get("/myconext/api/sp/create-from-institution/oidc-redirect")
                .getHeader("Location");
        assertTrue(location.startsWith("http://localhost:3001/create-from-institution/attribute-missing"));
    }

    @Test
    public void spCreateFromInstitutionRedirectWrongHash() throws JsonProcessingException {
        Map<Object, Object> userInfo = userInfoMap("new-user@qwerty.com");
        String hash = getHashFromCreateInstitutionFlow(userInfo);

        given()
                .when()
                .contentType(ContentType.JSON)
                .queryParam("hash", hash + "bogus")
                .get("/myconext/api/sp/create-from-institution/info")
                .then()
                .statusCode(403);
    }

    @Test
    public void spCreateFromInstitutionRedirectInfo() throws JsonProcessingException {
        Map<Object, Object> userInfo = userInfoMap("new-user@qwerty.com");
        String hash = getHashFromCreateInstitutionFlow(userInfo);

        Map<String, String> info = given()
                .when()
                .contentType(ContentType.JSON)
                .queryParam("hash", hash)
                .get("/myconext/api/sp/create-from-institution/info")
                .as(new TypeRef<>() {
                });
        assertEquals(userInfo, info);
    }

    @Test
    public void spCreateFromInstitutionResendMail() throws JsonProcessingException {
        Map<Object, Object> userInfo = userInfoMap("new-user@qwerty.com");
        String hash = getHashFromCreateInstitutionFlow(userInfo);
        //We can only resent if the first mail is sent
        CreateInstitutionEduID createInstitutionEduID = new CreateInstitutionEduID(hash, "new@example.com", true);
        given()
                .when()
                .contentType(ContentType.JSON)
                .body(createInstitutionEduID)
                .post("/myconext/api/sp/create-from-institution/email")
                .then()
                .statusCode(200);

        given()
                .when()
                .contentType(ContentType.JSON)
                .queryParam("hash", hash)
                .get("/myconext/api/sp/create-from-institution/resendMail")
                .then()
                .statusCode(200);
    }

    @Test
    public void spCreateFromInstitutionResendEmailWrongHash() throws JsonProcessingException {
        Map<Object, Object> userInfo = userInfoMap("new-user@qwerty.com");
        String hash = getHashFromCreateInstitutionFlow(userInfo);

        given()
                .when()
                .contentType(ContentType.JSON)
                .queryParam("hash", hash + "bogus")
                .get("/myconext/api/sp/create-from-institution/resendMail")
                .then()
                .statusCode(403);
    }

    @Test
    public void spCreateFromInstitutionLinkFromInstitutionDuplicateEmail() throws JsonProcessingException {
        Map<Object, Object> userInfo = userInfoMap("new-user@qwerty.com");
        String hash = getHashFromCreateInstitutionFlow(userInfo);
        CreateInstitutionEduID createInstitutionEduID = new CreateInstitutionEduID(hash, "jdoe@example.com", true);
        given()
                .when()
                .contentType(ContentType.JSON)
                .body(createInstitutionEduID)
                .post("/myconext/api/sp/create-from-institution/email")
                .then()
                .statusCode(409);
    }

    @Test
    public void spCreateFromInstitutionLinkFromInstitutionUserNotFound() throws JsonProcessingException {
        Map<Object, Object> userInfo = userInfoMap("new-user@qwerty.com");
        String hash = getHashFromCreateInstitutionFlow(userInfo);
        CreateInstitutionEduID createInstitutionEduID = new CreateInstitutionEduID(hash, "new@example.com", false);
        given()
                .when()
                .contentType(ContentType.JSON)
                .body(createInstitutionEduID)
                .post("/myconext/api/sp/create-from-institution/email")
                .then()
                .statusCode(404);
    }

    @Test
    public void spCreateFromInstitutionLinkFromInstitutionNewUser() throws JsonProcessingException {
        Map<Object, Object> userInfo = userInfoMap("new-user@qwerty.com");
        String hash = getHashFromCreateInstitutionFlow(userInfo);
        CreateInstitutionEduID createInstitutionEduID = new CreateInstitutionEduID(hash, "new@example.com", true);
        given()
                .when()
                .contentType(ContentType.JSON)
                .body(createInstitutionEduID)
                .post("/myconext/api/sp/create-from-institution/email")
                .then()
                .statusCode(200);

        RequestInstitutionEduID requestInstitutionEduID = requestInstitutionEduIDRepository.findByHash(hash).get();
        assertEquals("new@example.com", requestInstitutionEduID.getCreateInstitutionEduID().getEmail());
    }

    @Test
    public void spCreateFromInstitutionLinkFromInstitutionExistingUser() throws JsonProcessingException {
        Map<Object, Object> userInfo = userInfoMap("new-user@qwerty.com");
        String hash = getHashFromCreateInstitutionFlow(userInfo);
        CreateInstitutionEduID createInstitutionEduID = new CreateInstitutionEduID(hash, "jdoe@example.com", false);
        given()
                .when()
                .contentType(ContentType.JSON)
                .body(createInstitutionEduID)
                .post("/myconext/api/sp/create-from-institution/email")
                .then()
                .statusCode(200);

        RequestInstitutionEduID requestInstitutionEduID = requestInstitutionEduIDRepository.findByHash(hash).get();
        assertEquals("jdoe@example.com", requestInstitutionEduID.getCreateInstitutionEduID().getEmail());
    }

    @Test
    public void spCreateFromInstitutionLinkFromInstitutionWrongHash() throws JsonProcessingException {
        Map<Object, Object> userInfo = userInfoMap("new-user@qwerty.com");
        String hash = getHashFromCreateInstitutionFlow(userInfo);
        CreateInstitutionEduID createInstitutionEduID = new CreateInstitutionEduID(hash + "bogus", "jdoe@example.com", false);
        given()
                .when()
                .contentType(ContentType.JSON)
                .body(createInstitutionEduID)
                .post("/myconext/api/sp/create-from-institution/email")
                .then()
                .statusCode(403);
    }

    @SneakyThrows
    @Test
    public void spCreateFromInstitutionLinkFromInstitutionFinishNewUser() throws JsonProcessingException {
        Map<Object, Object> userInfo = userInfoMap("new-user@qwerty.com");
        String hash = getHashFromCreateInstitutionFlow(userInfo);
        CreateInstitutionEduID createInstitutionEduID = new CreateInstitutionEduID(hash, "new@example.com", true);
        given()
                .when()
                .contentType(ContentType.JSON)
                .body(createInstitutionEduID)
                .post("/myconext/api/sp/create-from-institution/email")
                .then()
                .statusCode(200);

        RequestInstitutionEduID requestInstitutionEduID = requestInstitutionEduIDRepository.findByHash(hash).get();
        VerifyOneTimeLoginCode verifyOneTimeLoginCode = new VerifyOneTimeLoginCode(requestInstitutionEduID.getOneTimeLoginCode().getCode(), null, requestInstitutionEduID.getHash());
        //have to sleep some time, otherwise now() < createdAt + delay
        Thread.sleep(1000);
        String location = given().redirects().follow(false)
                .when()
                .contentType(ContentType.JSON)
                .body(verifyOneTimeLoginCode)
                .put("/myconext/api/sp/create-from-institution/verify")
                .getHeader("Location");
        User user = userRepository.findUserByEmailAndRateLimitedFalse("new@example.com").get();
        assertEquals("http://localhost:3000/create-from-institution-login?key=" + user.getCreateFromInstitutionKey(), location);
    }

    @SneakyThrows
    @Test
    public void spCreateFromInstitutionLinkFromInstitutionFinishLoginGui() throws JsonProcessingException {
        Map<Object, Object> userInfo = userInfoMap("new-user@qwerty.com");
        String hash = getHashFromCreateInstitutionFlow(userInfo);
        CreateInstitutionEduID createInstitutionEduID = new CreateInstitutionEduID(hash, "new@example.com", true);
        given()
                .when()
                .contentType(ContentType.JSON)
                .body(createInstitutionEduID)
                .post("/myconext/api/sp/create-from-institution/email")
                .then()
                .statusCode(200);

        //The flow was started by my-gui, see the 'app' parameter
        RequestInstitutionEduID requestInstitutionEduID = requestInstitutionEduIDRepository.findByHash(hash).get();
        requestInstitutionEduID.setGui("login");
        requestInstitutionEduIDRepository.save(requestInstitutionEduID);
        VerifyOneTimeLoginCode verifyOneTimeLoginCode = new VerifyOneTimeLoginCode(requestInstitutionEduID.getOneTimeLoginCode().getCode(), null, requestInstitutionEduID.getHash());
        //have to sleep some time, otherwise now() < createdAt + delay
        Thread.sleep(1000);
        String location = given().redirects().follow(false)
                .when()
                .contentType(ContentType.JSON)
                .body(verifyOneTimeLoginCode)
                .put("/myconext/api/sp/create-from-institution/verify")
                .getHeader("Location");
        User user = userRepository.findUserByEmailAndRateLimitedFalse("new@example.com").get();
        assertEquals("http://localhost:3004/create-from-institution-login?key=" + user.getCreateFromInstitutionKey(), location);
    }

    @SneakyThrows
    @Test
    public void spCreateFromInstitutionLinkFromInstitutionFinishExistingUser() throws JsonProcessingException {
        Map<Object, Object> userInfo = userInfoMap("new-user@qwerty.com");
        String hash = getHashFromCreateInstitutionFlow(userInfo);
        CreateInstitutionEduID createInstitutionEduID = new CreateInstitutionEduID(hash, "jdoe@example.com", false);
        given()
                .when()
                .contentType(ContentType.JSON)
                .body(createInstitutionEduID)
                .post("/myconext/api/sp/create-from-institution/email")
                .then()
                .statusCode(200);

        RequestInstitutionEduID requestInstitutionEduID = requestInstitutionEduIDRepository.findByHash(hash).get();
        VerifyOneTimeLoginCode verifyOneTimeLoginCode = new VerifyOneTimeLoginCode(requestInstitutionEduID.getOneTimeLoginCode().getCode(), null, requestInstitutionEduID.getHash());
        //have to sleep some time, otherwise now() < createdAt + delay
        Thread.sleep(1000);

        String location = given().redirects().follow(false)
                .when()
                .contentType(ContentType.JSON)
                .body(verifyOneTimeLoginCode)
                .put("/myconext/api/sp/create-from-institution/verify")
                .getHeader("Location");
        User user = userRepository.findUserByEmailAndRateLimitedFalse("jdoe@example.com").get();
        assertEquals("http://localhost:3000/create-from-institution-login?key=" + user.getCreateFromInstitutionKey(), location);
    }

    @SneakyThrows
    @Test
    public void spCreateFromInstitutionFinishExistingPendingMobileUser() {
        //Simulate an account created with /mobile/api/idp/v2/create of which the one-time code is not yet verified
        User pendingUser = userRepository.findOneUserByEmail("jdoe@example.com");
        pendingUser.setNewUser(true);
        pendingUser.setCreateFromInstitutionKey("mobile-v2-hash");
        pendingUser.setCreateFromInstitutionKeyVerificationPending(true);
        pendingUser.startOneTimeLoginCode("123456");
        userRepository.save(pendingUser);

        Map<Object, Object> userInfo = userInfoMap("new-user@qwerty.com");
        String hash = getHashFromCreateInstitutionFlow(userInfo);
        CreateInstitutionEduID createInstitutionEduID = new CreateInstitutionEduID(hash, "jdoe@example.com", false);
        given()
                .when()
                .contentType(ContentType.JSON)
                .body(createInstitutionEduID)
                .post("/myconext/api/sp/create-from-institution/email")
                .then()
                .statusCode(200);

        RequestInstitutionEduID requestInstitutionEduID = requestInstitutionEduIDRepository.findByHash(hash).get();
        VerifyOneTimeLoginCode verifyOneTimeLoginCode = new VerifyOneTimeLoginCode(requestInstitutionEduID.getOneTimeLoginCode().getCode(), null, requestInstitutionEduID.getHash());
        //have to sleep some time, otherwise now() < createdAt + delay
        Thread.sleep(1000);
        given().redirects().follow(false)
                .when()
                .contentType(ContentType.JSON)
                .body(verifyOneTimeLoginCode)
                .put("/myconext/api/sp/create-from-institution/verify");

        User user = userRepository.findOneUserByEmail("jdoe@example.com");
        assertFalse(user.isCreateFromInstitutionKeyVerificationPending());
        assertNull(user.getOneTimeLoginCode());

        given().redirects().follow(false)
                .when()
                .queryParam("key", user.getCreateFromInstitutionKey())
                .get("/create-from-institution-login")
                .then()
                .statusCode(302);

        user = userRepository.findOneUserByEmail("jdoe@example.com");
        assertFalse(user.isNewUser());
        assertNull(user.getCreateFromInstitutionKey());
    }

    @SneakyThrows
    @Test
    public void spCreateFromInstitutionLinkFromInstitutionStoresAllowedReturnUrl() {
        ReflectionTestUtils.setField(accountLinkerController, "createFromInstitutionAllowedReturnDomains", List.of("myuniversity.nl"));

        Map<Object, Object> userInfo = userInfoMap("new-user@qwerty.com");
        CookieFilter cookieFilter = new CookieFilter();
        Map<String, String> results = given()
                .filter(cookieFilter)
                .when()
                .contentType(ContentType.JSON)
                .queryParam("return_to", "https://sitte.myuniversity.nl/landing")
                .get("/myconext/api/sp/create-from-institution")
                .as(new TypeRef<>() {
                });
        String state = UriComponentsBuilder.fromUriString(results.get("url")).build().getQueryParams().getFirst("state");

        stubForTokenUserInfo(userInfo);

        String location = given().redirects().follow(false)
                .filter(cookieFilter)
                .when()
                .queryParam("code", "123456")
                .queryParam("state", state)
                .contentType(ContentType.JSON)
                .get("/myconext/api/sp/create-from-institution/oidc-redirect")
                .getHeader("Location");
        String hash = location.substring(location.indexOf("link/") + "link/".length());

        CreateInstitutionEduID createInstitutionEduID = new CreateInstitutionEduID(hash, "new@example.com", true);
        given()
                .when()
                .contentType(ContentType.JSON)
                .body(createInstitutionEduID)
                .post("/myconext/api/sp/create-from-institution/email")
                .then()
                .statusCode(200);

        RequestInstitutionEduID requestInstitutionEduID = requestInstitutionEduIDRepository.findByHash(hash).get();
        VerifyOneTimeLoginCode verifyOneTimeLoginCode = new VerifyOneTimeLoginCode(requestInstitutionEduID.getOneTimeLoginCode().getCode(), null, requestInstitutionEduID.getHash());
        Thread.sleep(1000);

        given().redirects().follow(false)
                .when()
                .contentType(ContentType.JSON)
                .body(verifyOneTimeLoginCode)
                .put("/myconext/api/sp/create-from-institution/verify")
                .then()
                .statusCode(302);

        User user = userRepository.findUserByEmailAndRateLimitedFalse("new@example.com").get();
        assertEquals("https://sitte.myuniversity.nl/landing", user.getCreateFromInstitutionReturnUrl());
    }

    @SneakyThrows
    @Test
    public void spCreateFromInstitutionVerifyReturnsJsonLocationForSpaClient() {
        Map<Object, Object> userInfo = userInfoMap("new-user@qwerty.com");
        String hash = getHashFromCreateInstitutionFlow(userInfo);
        CreateInstitutionEduID createInstitutionEduID = new CreateInstitutionEduID(hash, "new@example.com", true);
        given()
                .when()
                .contentType(ContentType.JSON)
                .body(createInstitutionEduID)
                .post("/myconext/api/sp/create-from-institution/email")
                .then()
                .statusCode(200);

        RequestInstitutionEduID requestInstitutionEduID = requestInstitutionEduIDRepository.findByHash(hash).get();
        VerifyOneTimeLoginCode verifyOneTimeLoginCode = new VerifyOneTimeLoginCode(requestInstitutionEduID.getOneTimeLoginCode().getCode(), null, requestInstitutionEduID.getHash());
        Thread.sleep(1000);

        Map<String, String> response = given()
                .when()
                .accept(ContentType.JSON)
                .contentType(ContentType.JSON)
                .body(verifyOneTimeLoginCode)
                .put("/myconext/api/sp/create-from-institution/verify")
                .then()
                .statusCode(201)
                .extract()
                .as(new TypeRef<>() {
                });

        User user = userRepository.findUserByEmailAndRateLimitedFalse("new@example.com").get();
        assertEquals("http://localhost:3000/create-from-institution-login?key=" + user.getCreateFromInstitutionKey(), response.get("location"));
    }

    @Test
    public void spCreateFromInstitutionLinkFromInstitutionFinishUserNotFound() throws JsonProcessingException, InterruptedException {
        Map<Object, Object> userInfo = userInfoMap("new-user@qwerty.com");
        String hash = getHashFromCreateInstitutionFlow(userInfo);
        CreateInstitutionEduID createInstitutionEduID = new CreateInstitutionEduID(hash, "jdoe@example.com", false);
        given()
                .when()
                .contentType(ContentType.JSON)
                .body(createInstitutionEduID)
                .post("/myconext/api/sp/create-from-institution/email")
                .then()
                .statusCode(200);

        RequestInstitutionEduID requestInstitutionEduID = requestInstitutionEduIDRepository.findByHash(hash).get();
        requestInstitutionEduID.setUserId("bogus");
        requestInstitutionEduIDRepository.save(requestInstitutionEduID);
        VerifyOneTimeLoginCode verifyOneTimeLoginCode = new VerifyOneTimeLoginCode(requestInstitutionEduID.getOneTimeLoginCode().getCode(), null, requestInstitutionEduID.getHash());
        //have to sleep some time, otherwise now() < createdAt + delay
        Thread.sleep(1000);

        given().redirects().follow(false)
                .when()
                .contentType(ContentType.JSON)
                .body(verifyOneTimeLoginCode)
                .put("/myconext/api/sp/create-from-institution/verify")
                .then()
                .statusCode(404);
    }

    @Test
    public void issuers() {
        List<VerifyIssuer> issuers = given()
                .when()
                .contentType(ContentType.JSON)
                .get("/myconext/api/sp/idin/issuers")
                .as(new TypeRef<>() {
                });
        assertEquals(7, issuers.size());
        assertEquals(List.of(
                "ABNANL2A",
                "ASNBNL21",
                "BUNQNL2A",
                "INGBNL2A",
                "RABONL2U",
                "RBRBNL21",
                "SNSBNL2A"
        ), issuers.stream().map(VerifyIssuer::getId).sorted().collect(Collectors.toList()));
    }

    @Test
    public void spVerifyIDFlow() throws IOException {
        AuthorizationURL authorizationURL = given().redirects().follow(false)
                .when()
                .queryParam("idpScoping", IdpScoping.idin)
                .queryParam("bankId", "RABONL2U")
                .contentType(ContentType.JSON)
                .get("/myconext/api/sp/verify/link")
                .as(AuthorizationURL.class);
        String url = authorizationURL.getUrl();
        assertTrue(url.startsWith("http://localhost:8098/broker/sp/oidc/authenticate"));

        MultiValueMap<String, String> queryParams = UriComponentsBuilder.fromUriString(url).build().getQueryParams();
        String expectedScope = "openid%20dateofbirth%20name%20idp_scoping:idin%20signicat:param:idin_idp:RABONL2U";
        assertEquals(expectedScope, queryParams.getFirst("scope"));

        String state = queryParams.getFirst("state");
        //Now call the redirect URI for the redirect by iDIN or eHerkenning
        stubFor(post(urlPathMatching("/broker/sp/oidc/token")).willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody(objectMapper.writeValueAsString(Collections.singletonMap("access_token", "123456")))));
        String userInfo = readFile("verify/idin.json");
        stubFor(post(urlPathMatching("/broker/sp/oidc/userinfo")).willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody(userInfo)));

        String location = given().redirects().follow(false)
                .when()
                .queryParam("code", "123456")
                .queryParam("state", state)
                .contentType(ContentType.JSON)
                .get("/myconext/api/sp/verify/redirect")
                .getHeader("Location");

        assertTrue(location.startsWith("http://localhost:3001/personal?verify="));

        User user = userRepository.findOneUserByEmail("jdoe@example.com");
        assertEquals(1, user.getExternalLinkedAccounts().size());
    }

    @Test
    public void spVerifyIDErrorFlow() throws IOException {
        AuthorizationURL authorizationURL = given().redirects().follow(false)
                .when()
                .queryParam("idpScoping", IdpScoping.idin)
                .queryParam("bankId", "RABONL2U")
                .contentType(ContentType.JSON)
                .get("/myconext/api/sp/verify/link")
                .as(AuthorizationURL.class);
        String url = authorizationURL.getUrl();
        MultiValueMap<String, String> queryParams = UriComponentsBuilder.fromUriString(url).build().getQueryParams();

        //Now call the redirect URI for the redirect by iDIN or eHerkenning
        stubFor(post(urlPathMatching("/broker/sp/oidc/token")).willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody(objectMapper.writeValueAsString(Collections.singletonMap("access_token", "123456")))));
        String userInfo = readFile("verify/idin.json");
        stubFor(post(urlPathMatching("/broker/sp/oidc/userinfo")).willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody(userInfo)));

        String location = given().redirects().follow(false)
                .when()
                .queryParam("error_description", "User cancelled state")
                .contentType(ContentType.JSON)
                .get("/myconext/api/sp/verify/redirect")
                .getHeader("Location");

        assertTrue(location.startsWith("http://localhost:3001/external-account-linked-error"));
    }

    @Test
    public void idpVerifyIDFlow() throws IOException {
        ClientAuthenticationResponse magicLinkResponse = oneTimeLoginCodeRequest(user("jdoe@example.com"), HttpMethod.PUT);
        authenticateMagicLink(magicLinkResponse);

        String authorizationURL = given().redirects().follow(false)
                .when()
                .queryParam("idpScoping", IdpScoping.eherkenning)
                .contentType(ContentType.JSON)
                .pathParam("id", magicLinkResponse.authenticationRequestId)
                .get("/myconext/api/idp/verify/link/{id}")
                .header("Location");

        assertTrue(authorizationURL.startsWith("http://localhost:8098/broker/sp/oidc/authenticate"));

        MultiValueMap<String, String> queryParams = UriComponentsBuilder
                .fromUriString(authorizationURL)
                .build().getQueryParams();
        String scope = URLDecoder.decode(queryParams.getFirst("scope"), Charset.defaultCharset());
        assertEquals("openid dateofbirth name idp_scoping:eherkenning", scope);

        String state = queryParams.getFirst("state");
        //Now call the redirect URI for the redirect by iDIN or eHerkenning
        stubFor(post(urlPathMatching("/broker/sp/oidc/token")).willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody(objectMapper.writeValueAsString(Collections.singletonMap("access_token", "123456")))));
        String userInfo = readFile("verify/eherkenning.json");
        stubFor(post(urlPathMatching("/broker/sp/oidc/userinfo")).willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody(userInfo)));

        String location = given().redirects().follow(false)
                .when()
                .queryParam("code", "123456")
                .queryParam("state", state)
                .contentType(ContentType.JSON)
                .get("/myconext/api/idp/verify/redirect")
                .getHeader("Location");

        assertTrue(location.startsWith("http://localhost:8081/saml/guest-idp/magic?h="));

        User user = userRepository.findOneUserByEmail("jdoe@example.com");
        assertEquals(1, user.getExternalLinkedAccounts().size());

        SamlAuthenticationRequest samlAuthenticationRequest = authenticationRequestRepository.findById(magicLinkResponse.authenticationRequestId).get();
        location = given().redirects().follow(false)
                .when()
                .queryParam("h", samlAuthenticationRequest.getHash())
                .cookie(BROWSER_SESSION_COOKIE_NAME, "true")
                .get("/saml/guest-idp/magic")
                .header("Location");
        assertTrue(location.startsWith("http://localhost:3000/confirm-stepup?h="));
    }

    @Test
    public void idpVerifyIDErrorFlow() throws IOException {
        ClientAuthenticationResponse magicLinkResponse = oneTimeLoginCodeRequest(user("jdoe@example.com"), HttpMethod.PUT);
        authenticateMagicLink(magicLinkResponse);

        String authorizationURL = given().redirects().follow(false)
                .when()
                .queryParam("idpScoping", IdpScoping.eherkenning)
                .contentType(ContentType.JSON)
                .pathParam("id", magicLinkResponse.authenticationRequestId)
                .get("/myconext/api/idp/verify/link/{id}")
                .header("Location");
        MultiValueMap<String, String> queryParams = UriComponentsBuilder
                .fromUriString(authorizationURL)
                .build().getQueryParams();
        String state = queryParams.getFirst("state");
        //Now call the redirect URI for the redirect by iDIN or eHerkenning
        stubFor(post(urlPathMatching("/broker/sp/oidc/token")).willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody(objectMapper.writeValueAsString(Collections.singletonMap("access_token", "123456")))));
        String userInfo = readFile("verify/eherkenning.json");
        stubFor(post(urlPathMatching("/broker/sp/oidc/userinfo")).willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody(userInfo)));

        String location = given().redirects().follow(false)
                .when()
                .queryParam("error_description", "Error")
                .contentType(ContentType.JSON)
                .get("/myconext/api/idp/verify/redirect")
                .getHeader("Location");

        assertTrue(location.startsWith("http://localhost:3000/external-account-linked-error?"));
    }

    private Map<Object, Object> userInfoMap(String eppn) {
        return Map.of(
                "eduperson_principal_name", eppn,
                "given_name", "Toto",
                "family_name", "Soo",
                "schac_home_organization", "qwerty.com"
        );
    }

    private String getHashFromCreateInstitutionFlow(Map<Object, Object> userInfo) throws JsonProcessingException {
        CookieFilter cookieFilter = new CookieFilter();
        Map<String, String> results = given()
                .filter(cookieFilter)
                .when()
                .contentType(ContentType.JSON)
                .get("/myconext/api/sp/create-from-institution")
                .as(new TypeRef<>() {
                });
        String state = UriComponentsBuilder.fromUriString(results.get("url")).build().getQueryParams().getFirst("state");

        stubForTokenUserInfo(userInfo);

        String location = given().redirects().follow(false)
                .filter(cookieFilter)
                .when()
                .queryParam("code", "123456")
                .queryParam("state", state)
                .contentType(ContentType.JSON)
                .get("/myconext/api/sp/create-from-institution/oidc-redirect")
                .getHeader("Location");
        assertTrue(location.startsWith("http://localhost:3001/create-from-institution/link/"));

        return location.substring(location.indexOf("link/") + "link/".length());
    }

    private String stateParameterSp() {
        return linkState("mdoe@example.com");
    }

    private String stateParameterIdP(String authenticationRequestId) {
        return String.format("id=%s&state=%s", authenticationRequestId, stateParameterSp());
    }
}
