package myconext.localidp;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.opensaml.core.xml.XMLObject;
import org.opensaml.core.xml.schema.XSAny;
import org.opensaml.core.xml.schema.XSString;
import org.opensaml.saml.saml2.core.Assertion;
import org.opensaml.saml.saml2.core.Attribute;
import org.opensaml.saml.saml2.core.AuthnStatement;
import org.opensaml.saml.saml2.core.Response;
import org.opensaml.saml.saml2.core.Status;
import org.opensaml.saml.saml2.core.StatusCode;
import org.opensaml.saml.saml2.core.StatusMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.StreamSupport;

/**
 * Minimal OpenID Connect provider that replaces OIDC-NG and EngineBlock of SURFconext for the login of my-gui: the
 * authorization request is translated into a SAML AuthnRequest for the guest IdP of this application and the
 * attributes of the SAML response are released as claims. State is kept in memory, so it is for local development only.
 */
@RestController
@Profile(LocalIdpConfiguration.PROFILE)
@RequestMapping(LocalIdpConfiguration.BASE_PATH)
public class LocalOidcProviderController {

    private static final Log LOG = LogFactory.getLog(LocalOidcProviderController.class);

    private static final Duration AUTHORIZATION_TTL = Duration.ofMinutes(30);
    private static final Duration CODE_TTL = Duration.ofMinutes(2);
    private static final Duration TOKEN_TTL = Duration.ofHours(1);

    private static final String UID_ATTRIBUTE = "urn:mace:dir:attribute-def:uid";
    private static final Map<String, String> SINGLE_VALUED_CLAIMS = Map.of(
            "urn:mace:dir:attribute-def:mail", "email",
            "urn:mace:dir:attribute-def:givenName", "given_name",
            "urn:mace:dir:attribute-def:sn", "family_name",
            "urn:mace:dir:attribute-def:displayName", "name",
            "urn:mace:dir:attribute-def:eduPersonPrincipalName", "eduperson_principal_name",
            "urn:mace:terena.org:attribute-def:schacHomeOrganization", "schac_home_organization",
            "urn:mace:eduid.nl:1.1", "eduid"
    );

    private interface Expiring {
        Instant expiresAt();
    }

    private record PendingAuthorization(String clientId, String redirectUri, String state, String nonce,
                                        String authnRequestId, Instant expiresAt) implements Expiring {
    }

    private record Identity(String subject, Instant authTime, Map<String, Object> claims) {
    }

    private record IssuedCode(String clientId, String redirectUri, String nonce, Identity identity,
                              Instant expiresAt) implements Expiring {
    }

    private record IssuedToken(Identity identity, Instant expiresAt) implements Expiring {
    }

    private final Map<String, PendingAuthorization> pendingAuthorizations = new ConcurrentHashMap<>();
    private final Map<String, IssuedCode> codes = new ConcurrentHashMap<>();
    private final Map<String, IssuedToken> accessTokens = new ConcurrentHashMap<>();

    private final LocalSpSamlService samlService;
    private final List<ClientRegistration> clientRegistrations;
    private final String issuer;
    private final String idpSsoUrl;
    private final String redirectUriPrefix;
    private final RSAKey signingKey;
    private final JwtEncoder jwtEncoder;

    public LocalOidcProviderController(LocalSpSamlService samlService,
                                       InMemoryClientRegistrationRepository clientRegistrationRepository,
                                       @Value("${local_idp.base_url}") String issuer,
                                       @Value("${local_idp.idp_sso_url}") String idpSsoUrl,
                                       @Value("${local_idp.redirect_uri_prefix}") String redirectUriPrefix) throws JOSEException {
        this.samlService = samlService;
        this.clientRegistrations = StreamSupport.stream(clientRegistrationRepository.spliterator(), false).toList();
        this.issuer = issuer;
        this.idpSsoUrl = idpSsoUrl;
        this.redirectUriPrefix = redirectUriPrefix;
        this.signingKey = new RSAKeyGenerator(2048)
                .keyID(UUID.randomUUID().toString())
                .keyUse(KeyUse.SIGNATURE)
                .algorithm(JWSAlgorithm.RS256)
                .generate();
        this.jwtEncoder = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(this.signingKey)));
    }

    @GetMapping("/authorize")
    public ResponseEntity<String> authorize(@RequestParam("response_type") String responseType,
                                            @RequestParam("client_id") String clientId,
                                            @RequestParam("redirect_uri") String redirectUri,
                                            @RequestParam("state") String state,
                                            @RequestParam(value = "nonce", required = false) String nonce,
                                            @RequestParam(value = "prompt", required = false) String prompt,
                                            @RequestParam(value = "acr_values", required = false) String acrValues) {
        // Errors are not redirected to an unverified redirect_uri, see RFC 6749 section 4.1.2.1
        boolean registeredRedirectUri = this.clientRegistrations.stream()
                .filter(registration -> registration.getClientId().equals(clientId))
                .anyMatch(registration -> redirectUri.equals(this.redirectUriPrefix + registration.getRegistrationId()));
        if (!registeredRedirectUri) {
            return badRequest("Unknown client_id or not registered redirect_uri");
        }
        if (!"code".equals(responseType)) {
            return badRequest("Unsupported response_type");
        }
        List<String> authnContextClassRefs = StringUtils.hasText(acrValues) ?
                Arrays.stream(acrValues.trim().split("\\s+")).toList() : List.of();
        boolean forceAuthn = StringUtils.hasText(prompt) && Arrays.asList(prompt.split("\\s+")).contains("login");

        LocalSpSamlService.EncodedAuthnRequest authnRequest =
                this.samlService.createAuthnRequest(this.idpSsoUrl, forceAuthn, clientId, authnContextClassRefs);
        String relayState = UUID.randomUUID().toString();
        put(this.pendingAuthorizations, relayState, new PendingAuthorization(clientId, redirectUri, state, nonce,
                authnRequest.id(), Instant.now().plus(AUTHORIZATION_TTL)));

        String location = this.idpSsoUrl + "?SAMLRequest=" + urlEncode(authnRequest.samlRequest()) +
                "&RelayState=" + urlEncode(relayState);
        LOG.debug(String.format("Local IdP: redirecting authorization request of %s to the guest IdP", clientId));
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(location)).build();
    }

    @PostMapping(value = "/acs", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    public ResponseEntity<String> assertionConsumerService(@RequestParam("SAMLResponse") String samlResponse,
                                                           @RequestParam(value = "RelayState", required = false) String relayState) {
        Optional<PendingAuthorization> optionalPending = take(this.pendingAuthorizations, relayState);
        if (optionalPending.isEmpty()) {
            return badRequest("Unknown or expired RelayState");
        }
        PendingAuthorization pending = optionalPending.get();
        Response response;
        try {
            response = this.samlService.parseValidatedResponse(samlResponse, pending.authnRequestId());
        } catch (Exception e) {
            // Also the checked exceptions of OpenSAML, which are sneaky thrown by the saml-idp library
            LOG.error("Local IdP: invalid SAMLResponse", e);
            return errorRedirect(pending, "server_error", "Invalid SAMLResponse");
        }
        Optional<Status> status = Optional.ofNullable(response.getStatus());
        String statusCode = status.map(Status::getStatusCode).map(StatusCode::getValue).orElse("");
        if (!StatusCode.SUCCESS.equals(statusCode) || response.getAssertions().isEmpty()) {
            String statusMessage = status.map(Status::getStatusMessage).map(StatusMessage::getValue).orElse(statusCode);
            return errorRedirect(pending, "access_denied", statusMessage);
        }
        Optional<Identity> identity = identity(response.getAssertions().getFirst());
        if (identity.isEmpty()) {
            return errorRedirect(pending, "access_denied", "Missing uid or schacHomeOrganization");
        }

        String code = UUID.randomUUID().toString();
        put(this.codes, code, new IssuedCode(pending.clientId(), pending.redirectUri(), pending.nonce(), identity.get(),
                Instant.now().plus(CODE_TTL)));
        return redirect(pending.redirectUri(), Map.of("code", code, "state", pending.state()));
    }

    @PostMapping(value = "/token", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> token(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
                                                     @RequestParam("grant_type") String grantType,
                                                     @RequestParam("code") String code,
                                                     @RequestParam("redirect_uri") String redirectUri) {
        Optional<ClientRegistration> optionalClient = authenticateClient(authorization);
        if (optionalClient.isEmpty()) {
            return tokenError(HttpStatus.UNAUTHORIZED, "invalid_client");
        }
        if (!"authorization_code".equals(grantType)) {
            return tokenError(HttpStatus.BAD_REQUEST, "unsupported_grant_type");
        }
        String clientId = optionalClient.get().getClientId();
        Optional<IssuedCode> optionalCode = take(this.codes, code);
        if (optionalCode.isEmpty() || !optionalCode.get().clientId().equals(clientId)
                || !optionalCode.get().redirectUri().equals(redirectUri)) {
            return tokenError(HttpStatus.BAD_REQUEST, "invalid_grant");
        }
        IssuedCode issuedCode = optionalCode.get();
        Identity identity = issuedCode.identity();
        Instant now = Instant.now();

        JwtClaimsSet.Builder idTokenClaims = JwtClaimsSet.builder()
                .issuer(this.issuer)
                .subject(identity.subject())
                .audience(List.of(clientId))
                .issuedAt(now)
                .expiresAt(now.plus(TOKEN_TTL))
                .claim("auth_time", identity.authTime().getEpochSecond());
        if (StringUtils.hasText(issuedCode.nonce())) {
            idTokenClaims.claim("nonce", issuedCode.nonce());
        }
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId(this.signingKey.getKeyID()).build();
        String idToken = this.jwtEncoder.encode(JwtEncoderParameters.from(header, idTokenClaims.build())).getTokenValue();

        String accessToken = UUID.randomUUID().toString();
        put(this.accessTokens, accessToken, new IssuedToken(identity, now.plus(TOKEN_TTL)));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("access_token", accessToken);
        body.put("token_type", "Bearer");
        body.put("expires_in", TOKEN_TTL.toSeconds());
        body.put("scope", "openid");
        body.put("id_token", idToken);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }

    @RequestMapping(value = "/userinfo", method = {RequestMethod.GET, RequestMethod.POST},
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> userInfo(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        String prefix = "Bearer ";
        Optional<IssuedToken> optionalToken = authorization != null && authorization.startsWith(prefix) ?
                valid(this.accessTokens, authorization.substring(prefix.length())) : Optional.empty();
        return optionalToken
                .map(token -> ResponseEntity.ok(token.identity().claims()))
                .orElseGet(() -> ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                        .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer error=\"invalid_token\"")
                        .build());
    }

    @GetMapping(value = "/certs", produces = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, Object> certs() {
        return new JWKSet(this.signingKey).toPublicJWKSet().toJSONObject();
    }

    @GetMapping(value = "/metadata", produces = MediaType.APPLICATION_XML_VALUE)
    public String metadata() {
        return this.samlService.serviceProviderMetaData();
    }

    private Optional<ClientRegistration> authenticateClient(String authorization) {
        String prefix = "Basic ";
        if (authorization == null || !authorization.startsWith(prefix)) {
            return Optional.empty();
        }
        String decoded;
        try {
            decoded = new String(Base64.getDecoder().decode(authorization.substring(prefix.length())), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
        int separator = decoded.indexOf(':');
        if (separator < 0) {
            return Optional.empty();
        }
        // The client credentials are form-encoded before they are base64 encoded, see RFC 6749 section 2.3.1
        String clientId = URLDecoder.decode(decoded.substring(0, separator), StandardCharsets.UTF_8);
        String clientSecret = URLDecoder.decode(decoded.substring(separator + 1), StandardCharsets.UTF_8);
        return this.clientRegistrations.stream()
                .filter(registration -> registration.getClientId().equals(clientId)
                        && Objects.equals(registration.getClientSecret(), clientSecret))
                .findFirst();
    }

    private Optional<Identity> identity(Assertion assertion) {
        Map<String, Object> claims = new LinkedHashMap<>();
        List<String> uids = new ArrayList<>();
        assertion.getAttributeStatements().stream()
                .flatMap(statement -> statement.getAttributes().stream())
                .forEach(attribute -> {
                    List<String> values = values(attribute);
                    if (UID_ATTRIBUTE.equals(attribute.getName())) {
                        uids.addAll(values);
                    } else if (SINGLE_VALUED_CLAIMS.containsKey(attribute.getName()) && !values.isEmpty()) {
                        claims.put(SINGLE_VALUED_CLAIMS.get(attribute.getName()), values.getFirst());
                    }
                });
        if (uids.isEmpty() || !(claims.get("schac_home_organization") instanceof String schacHomeOrganization)) {
            return Optional.empty();
        }
        // Same format as the collabPersonId that EngineBlock derives from the uid and schacHomeOrganization
        String subject = String.format("urn:collab:person:%s:%s", schacHomeOrganization, uids.getFirst());
        claims.put("uids", List.copyOf(uids));
        claims.put("sub", subject);
        Instant authTime = assertion.getAuthnStatements().stream()
                .map(AuthnStatement::getAuthnInstant)
                .filter(Objects::nonNull)
                .findFirst()
                .orElseGet(Instant::now);
        return Optional.of(new Identity(subject, authTime, Collections.unmodifiableMap(claims)));
    }

    private static List<String> values(Attribute attribute) {
        List<String> values = new ArrayList<>();
        for (XMLObject value : attribute.getAttributeValues()) {
            if (value instanceof XSString xsString && xsString.getValue() != null) {
                values.add(xsString.getValue());
            } else if (value instanceof XSAny xsAny && xsAny.getTextContent() != null) {
                values.add(xsAny.getTextContent());
            }
        }
        return values;
    }

    private static ResponseEntity<String> redirect(String redirectUri, Map<String, String> parameters) {
        StringBuilder location = new StringBuilder(redirectUri);
        char separator = redirectUri.contains("?") ? '&' : '?';
        for (Map.Entry<String, String> parameter : parameters.entrySet()) {
            location.append(separator).append(parameter.getKey()).append('=').append(urlEncode(parameter.getValue()));
            separator = '&';
        }
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(location.toString())).build();
    }

    private static ResponseEntity<String> errorRedirect(PendingAuthorization pending, String error, String description) {
        return redirect(pending.redirectUri(), Map.of(
                "error", error,
                "error_description", description,
                "state", pending.state()));
    }

    // Explicit text/plain, as the parameters are echoed in the error messages
    private static ResponseEntity<String> badRequest(String message) {
        return ResponseEntity.badRequest().contentType(MediaType.TEXT_PLAIN).body(message);
    }

    private static ResponseEntity<Map<String, Object>> tokenError(HttpStatus status, String error) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(Map.of("error", error));
    }

    private static String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static <T extends Expiring> void put(Map<String, T> store, String key, T value) {
        Instant now = Instant.now();
        store.values().removeIf(entry -> entry.expiresAt().isBefore(now));
        store.put(key, value);
    }

    private static <T extends Expiring> Optional<T> take(Map<String, T> store, String key) {
        return key == null ? Optional.empty() :
                Optional.ofNullable(store.remove(key)).filter(entry -> entry.expiresAt().isAfter(Instant.now()));
    }

    private static <T extends Expiring> Optional<T> valid(Map<String, T> store, String key) {
        return Optional.ofNullable(store.get(key)).filter(entry -> entry.expiresAt().isAfter(Instant.now()));
    }
}
