package myconext;


import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.restassured.RestAssured;
import io.restassured.config.ObjectMapperConfig;
import io.restassured.config.RestAssuredConfig;
import io.restassured.filter.Filter;
import io.restassured.http.Cookie;
import io.restassured.mapper.ObjectMapperType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;
import lombok.Getter;
import myconext.api.ClientAuthenticationResponse;
import myconext.api.HasUserRepository;
import myconext.manage.Manage;
import myconext.manage.MockManage;
import myconext.model.AccountBlock;
import myconext.model.*;
import myconext.repository.*;
import myconext.tiqr.TiqrConfiguration;
import org.apache.commons.codec.binary.Base64;
import org.apache.commons.io.IOUtils;
import org.junit.Before;
import org.junit.jupiter.api.BeforeEach;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.mongodb.core.BulkOperations;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.junit4.SpringRunner;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.util.UriComponentsBuilder;
import org.yaml.snakeyaml.Yaml;
import tiqr.org.SecretCipher;
import tiqr.org.model.Authentication;
import tiqr.org.model.Enrollment;
import tiqr.org.model.Registration;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static io.restassured.RestAssured.given;
import static java.nio.charset.StandardCharsets.UTF_8;
import static myconext.security.GuestIdpAuthenticationRequestFilter.BROWSER_SESSION_COOKIE_NAME;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;


/**
 * Override the @ActiveProfiles annotation if you don't want to have mock SAML authentication
 */
@RunWith(SpringRunner.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "mongodb_db=surf_id_test",
                "cron.node-cron-job-responsible=false",
                "email_guessing_sleep_millis=1",
                "resend_rate_limit_seconds=0",
                "sp_entity_id=https://engine.test.surfconext.nl/authentication/sp/metadata",
                "account_metadata_url=https://engine.test.surfconext.nl/authentication/sp/metadata",
                "spring.main.lazy-initialization=true",
                "eduid_api.oidcng_introspection_uri=http://localhost:8098/introspect",
                "cron.service-name-resolver-initial-delay-milliseconds=60000",
                "oidc.base-url=http://localhost:8098/",
                "sso_mfa_duration_seconds=-1000",
                "feature.requires_signed_authn_request=false",
                "feature.deny_disposable_email_providers=false",
                "verify.base_uri=http://localhost:8098",
                "host_headers.active=mijn.test2.eduid.nl",
                "feature.captcha_enabled=false",
                "service_desk_role_auto_provisioning=false",
                "oidc-token-api.enabled=false",
                // The signed WebAuthn fixtures in src/test/resources/webauthn are bound to this origin
                "account_origin=http://localhost:3000"
        })
@ActiveProfiles({"test"})
@SuppressWarnings("unchecked")
public abstract class AbstractIntegrationTest implements HasUserRepository {

    protected static final Manage manage = new MockManage(new ObjectMapper());

    @LocalServerPort
    protected int port;

    @Autowired
    protected MongoTemplate mongoTemplate;

    @Qualifier("jsonMapper")
    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    @Getter
    protected UserRepository userRepository;

    @Autowired
    protected ExternalUserRepository externalUserRepository;

    @Autowired
    protected AuthenticationRequestRepository authenticationRequestRepository;

    @Autowired
    protected PasswordResetHashRepository passwordResetHashRepository;

    @Autowired
    protected LinkAccountRequestRepository linkAccountRequestRepository;

    @Autowired
    protected ChangeEmailHashRepository changeEmailHashRepository;

    @Autowired
    protected EnrollmentRepository enrollmentRepository;

    @Autowired
    protected RegistrationRepository registrationRepository;

    @Autowired
    protected AuthenticationRepository authenticationRepository;

    @Autowired
    protected EmailsSendRepository emailsSendRepository;

    @Autowired
    protected RequestInstitutionEduIDRepository requestInstitutionEduIDRepository;

    private final SimpleDateFormat issueFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss");

    protected final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4, new SecureRandom());

    /**
     * Creates a server-stored, single-use account-link state token for the user with the given email
     */
    protected String linkState(String email) {
        return linkAccountRequestRepository.save(
                new LinkAccountRequest(myconext.crypto.HashGenerator.hash(), userRepository.findOneUserByEmail(email).getId())).getHash();
    }

    protected final Filter noopFilter = new NoopFilter();

    protected SecretCipher secretCipher;

    @Before
    @BeforeEach
    public void before() throws Exception {
        RestAssured.port = port;
        RestAssured.config = RestAssuredConfig.config()
                .objectMapperConfig(new ObjectMapperConfig(ObjectMapperType.JACKSON_2)
                        .jackson2ObjectMapperFactory((cls, charset) -> objectMapper));
        if (doSeed()) {
            Arrays.asList(SamlAuthenticationRequest.class, User.class, ExternalUser.class)
                    .forEach(clazz -> mongoTemplate.bulkOps(BulkOperations.BulkMode.ORDERED, clazz)
                            .remove(new Query())
                            .insert(readFromFile(clazz))
                            .execute());
            Arrays.asList(PasswordResetHash.class, ChangeEmailHash.class, Challenge.class, EmailsSend.class,
                            Registration.class, Authentication.class, Enrollment.class, LinkAccountRequest.class,
                            AccountBlock.class)
                    .forEach(clazz -> mongoTemplate.bulkOps(BulkOperations.BulkMode.ORDERED, clazz)
                            .remove(new Query())
                            .execute());
        }
    }

    protected boolean doSeed() {
        return true;
    }

    protected String samlAuthnRequest() throws IOException {
        return samlAuthnRequest(null);
    }

    protected String samlAuthnRequest(String relayState) throws IOException {
        Response response = samlAuthnRequestResponse(null, relayState);
        return extractAuthenticationRequestIdFromAuthnResponse(response);
    }

    protected String extractAuthenticationRequestIdFromAuthnResponse(Response response) {
        assertEquals(302, response.getStatusCode());

        String location = response.getHeader("Location");
        assertTrue(location.startsWith("http://localhost:3004/login/"));
        if (!location.contains("?")) {
            return location.substring(location.lastIndexOf("/") + 1);
        }
        return location.substring(location.lastIndexOf("/") + 1, location.lastIndexOf("?"));
    }

    protected Response samlAuthnRequestResponse(Cookie cookie, String relayState) throws IOException {
        return samlAuthnRequestResponseWithLoa(cookie, relayState, "");
    }

    protected ClientAuthenticationResponse oneTimeLoginCodeRequest(User user, HttpMethod method) throws IOException {
        String authenticationRequestId = samlAuthnRequest();
        return oneTimeLoginCodeRequest(new ClientAuthenticationRequest(authenticationRequestId, user, StringUtils.hasText(user.getPassword()), "response"), method);
    }

    protected ClientAuthenticationResponse oneTimeLoginCodeRequest(ClientAuthenticationRequest linkRequest, HttpMethod method) {
        RequestSpecification requestSpecification = given()
                .when()
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .body(linkRequest);

        String path = "/myconext/api/idp/generate_code_request";
        Response response = method.equals(HttpMethod.POST) ? requestSpecification.post(path) : requestSpecification.put(path);
        return new ClientAuthenticationResponse(linkRequest.getAuthenticationRequestId(), response.then());
    }

    protected String samlAuthnRequestEncoded(String loaLevel) throws IOException {
        String samlRequestTemplate = readFile("authn_request.xml");
        String samlRequest = String.format(samlRequestTemplate, UUID.randomUUID(), issueFormat.format(new Date()), loaLevel);
        return deflatedBase64encoded(samlRequest);
    }

    protected Response samlAuthnRequestResponseWithLoa(Cookie cookie, String relayState, String loaLevel) throws IOException {
        String samlRequestEncoded = samlAuthnRequestEncoded(loaLevel);
        Map<String, String> queryParams = new HashMap<>();
        queryParams.put("SAMLRequest", samlRequestEncoded);
        if (StringUtils.hasText(relayState)) {
            queryParams.put("RelayState", relayState);
        }
        return given().redirects().follow(false)
                .when()
                .queryParams(queryParams)
                .cookie(cookie != null ? cookie : new Cookie.Builder("dummy", "dummy").build())
                .get("/saml/guest-idp/SSO");
    }

    public static String readFile(String path) throws IOException {
        return IOUtils.toString(new ClassPathResource(path).getInputStream(), Charset.defaultCharset());
    }

    private String deflatedBase64encoded(String input) throws IOException {
        ByteArrayOutputStream bytesOut = new ByteArrayOutputStream();
        Deflater deflater = new Deflater(Deflater.DEFLATED, true);
        DeflaterOutputStream deflaterStream = new DeflaterOutputStream(bytesOut, deflater);
        deflaterStream.write(input.getBytes(Charset.defaultCharset()));
        deflaterStream.finish();
        return new String(Base64.encodeBase64(bytesOut.toByteArray()));
    }

    private <T> List<T> readFromFile(Class<T> clazz) {
        try {
            String name = AnnotationUtils.findAnnotation(clazz, Document.class).collection() + ".json";
            return objectMapper.readValue(new ClassPathResource(name).getInputStream(), new TypeReference<List<T>>() {
            });
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    protected <T> void doExpireWithFindProperty(Class<T> clazz, String property, String value) {
        T t = mongoTemplate.findOne(Query.query(Criteria.where(property).is(value)), clazz);
        Date expiresIn = Date.from(LocalDateTime.now().minusYears(10L).atZone(ZoneId.systemDefault()).toInstant());
        ReflectionTestUtils.setField(t, "expiresIn", expiresIn);
        mongoTemplate.save(t);
    }

    public User user(String email) {
        return user(email, "John", "Doe", "en");
    }

    public static User user(String email, String lang) {
        return user(email, "John", "Doe", lang);
    }

    public static User user(String email, String givenName, String familyName, String lang) {
        return new User(UUID.randomUUID().toString(), email, givenName, givenName, familyName, "surfguest.nl", lang,
                "http://mock-sp", manage);
    }

    protected void userSetPassword(User user, String plainTextPassword) {
        ReflectionTestUtils.setField(user, "password", plainTextPassword);
    }

    protected String doOpaqueAccessToken(boolean valid, String[] scopes, String filePart) throws IOException {
        List<String> scopeList = new ArrayList<>(Arrays.asList(scopes));
        scopeList.add("openid");

        String file = String.format("oidc/%s.json", valid ? filePart : "introspect-invalid-token");
        String introspectResult = IOUtils.toString(new ClassPathResource(file).getInputStream(), Charset.defaultCharset());
        String introspectResultWithScope = valid ? String.format(introspectResult, String.join(" ", scopeList)) : introspectResult;
        stubFor(post(urlPathMatching("/introspect")).willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody(introspectResultWithScope)));
        return UUID.randomUUID().toString();
    }

    protected String opaqueAccessTokenWithNoLinkedAccount(String... scopes) throws IOException {
        return doOpaqueAccessToken(true, scopes, "introspect_no_linked_accounts");
    }

    protected String opaqueAccessToken(boolean valid, String... scopes) throws IOException {
        return doOpaqueAccessToken(valid, scopes, "introspect");
    }

    protected void stubForTokenUserInfo(Map<Object, Object> userInfo) throws JsonProcessingException {
        stubFor(post(urlPathMatching("/oidc/token")).willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody(objectMapper.writeValueAsString(Collections.singletonMap("access_token", "123456")))));
        stubFor(post(urlPathMatching("/oidc/userinfo")).willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody(objectMapper.writeValueAsString(userInfo))));
    }

    protected Response get302Response(Response response, Optional<Filter> optionalCookieFilter, String queryParams) {
        //new user confirmation screen
        String uri = response.getHeader("Location");
        MultiValueMap<String, String> parameters = UriComponentsBuilder.fromUriString(uri).build().getQueryParams();
        String h = parameters.getFirst("h");
        assertNotNull("Redirect without 'h' parameter, can't continue the magic link flow: " + uri, h);
        response = given().redirects().follow(false)
                .when()
                .queryParam("h", h)
                .cookie(BROWSER_SESSION_COOKIE_NAME, "true")
                .filter(optionalCookieFilter.orElse(noopFilter))
                .get("/saml/guest-idp/magic" + queryParams);
        return response;
    }

    protected Response get302Response(Response response, Optional<Filter> optionalCookieFilter) {
        return get302Response(response, optionalCookieFilter, "");
    }

    protected String samlAuthnResponse(Response response, Optional<Filter> optionalCookieFilter) throws IOException {
        while (response.statusCode() == 302) {
            response = this.get302Response(response, optionalCookieFilter);
        }
        assertEquals(HttpStatus.OK.value(), response.getStatusCode());
        String html = IOUtils.toString(response.asInputStream(), Charset.defaultCharset());

        Matcher matcher = Pattern.compile("name=\"SAMLResponse\" value=\"(.*?)\"").matcher(html);
        matcher.find();
        return new String(java.util.Base64.getDecoder().decode(matcher.group(1)));
    }

    protected Response magicResponse(ClientAuthenticationResponse magicLinkResponse) {
        SamlAuthenticationRequest samlAuthenticationRequest = authenticationRequestRepository.findById(magicLinkResponse.authenticationRequestId).get();
        Response response = given().redirects().follow(false)
                .when()
                .queryParam("h", samlAuthenticationRequest.getHash())
                .cookie(BROWSER_SESSION_COOKIE_NAME, "true")
                .get("/saml/guest-idp/magic");

        while (response.getStatusCode() == 302) {
            response = get302Response(response, Optional.empty());
        }
        return response;
    }

    /**
     * Completes the authentication of the user bound to the authentication request (like clicking the magic link /
     * redirect after a successful code verification) without following the subsequent redirects.
     */
    protected Response authenticateMagicLink(ClientAuthenticationResponse magicLinkResponse) {
        SamlAuthenticationRequest samlAuthenticationRequest = authenticationRequestRepository.findById(magicLinkResponse.authenticationRequestId).get();
        return given().redirects().follow(false)
                .when()
                .queryParam("h", samlAuthenticationRequest.getHash())
                .cookie(BROWSER_SESSION_COOKIE_NAME, "true")
                .get("/saml/guest-idp/magic");
    }

    protected String samlResponse(ClientAuthenticationResponse magicLinkResponse) throws IOException {
        Response response = magicResponse(magicLinkResponse);
        return samlAuthnResponse(response, Optional.empty());
    }

    protected void clearExternalAccounts(String email) {
        User user = userRepository.findOneUserByEmail(email);
        user.getLinkedAccounts().clear();
        user.getExternalLinkedAccounts().clear();
        userRepository.save(user);

    }

    protected String decryptRegistrationSecret(String encryptedSecret) throws Exception {
        if (secretCipher == null) {
            TiqrConfiguration tiqrConfiguration = new Yaml().loadAs(new ClassPathResource("tiqr.configuration.yml")
                    .getInputStream(), TiqrConfiguration.class);
            this.secretCipher = new SecretCipher(tiqrConfiguration.getEncryptionSecret());
        }
        return this.secretCipher.decrypt(encryptedSecret);
    }


}
