package myconext.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import myconext.exceptions.UserNotFoundException;
import myconext.geo.GeoLocation;
import myconext.mail.MailBox;
import myconext.manage.Manage;
import myconext.model.ExternalLinkedAccount;
import myconext.model.IdpScoping;
import myconext.model.LinkedAccount;
import myconext.model.LoginOptions;
import myconext.model.LoginStatus;
import myconext.model.SamlAuthenticationRequest;
import myconext.model.StepUpStatus;
import myconext.model.User;
import myconext.model.UserLogin;
import myconext.model.Verification;
import myconext.notifications.ClientId;
import myconext.notifications.NotificationsService;
import myconext.repository.AuthenticationRequestRepository;
import myconext.repository.UserLoginRepository;
import myconext.repository.UserRepository;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.opensaml.core.xml.schema.XSURI;
import org.opensaml.saml.saml2.core.AuthnContextClassRef;
import org.opensaml.saml.saml2.core.AuthnRequest;
import org.opensaml.saml.saml2.core.Issuer;
import org.opensaml.saml.saml2.core.RequestedAuthnContext;
import org.opensaml.saml.saml2.core.RequesterID;
import org.opensaml.saml.saml2.core.Scoping;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import saml.DefaultSAMLService;
import saml.model.SAMLAttribute;
import saml.model.SAMLConfiguration;
import saml.model.SAMLStatus;

import java.io.IOException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.Charset;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

import static java.nio.charset.StandardCharsets.UTF_8;
import static java.util.function.Function.identity;
import static java.util.stream.Collectors.toList;
import static java.util.stream.Collectors.toMap;
import static myconext.crypto.HashGenerator.hash;
import static myconext.log.MDCContext.logLoginWithContext;
import static myconext.log.MDCContext.logWithContext;
import static myconext.security.CookieResolver.cookieByName;

@NoArgsConstructor(force = true)
public class GuestIdpAuthenticationRequestFilter extends OncePerRequestFilter {

    public static final String GUEST_IDP_REMEMBER_ME_COOKIE_NAME = "guest-idp-remember-me";
    public static final String TRACKING_DEVICE_COOKIE_NAME = "TRACKING_DEVICE";
    public static final String BROWSER_SESSION_COOKIE_NAME = "BROWSER_SESSION";
    public static final String REGISTER_MODUS_COOKIE_NAME = "REGISTER_MODUS";
    public static final String TIQR_COOKIE_NAME = "TIQR_COOKIE";
    public static final String REMEMBER_ME_QUESTION_ASKED_COOKIE_NAME = "REMEMBER_ME_QUESTION_ASKED_COOKIE";

    private static final Log LOG = LogFactory.getLog(GuestIdpAuthenticationRequestFilter.class);
    public static final String ROLE_MFA = "ROLE_MFA";

    private final PathPatternRequestMatcher ssoSamlRequestMatcher;
    private final PathPatternRequestMatcher magicSamlRequestMatcher;
    private final PathPatternRequestMatcher continueAfterLoginSamlRequestMatcher;
    private final PathPatternRequestMatcher metaDataSamlRequestMatcher;
    private final String loginGuiRedirectUrl;
    private final AuthenticationRequestRepository authenticationRequestRepository;
    private final IdentityProviderMetaData identityProviderMetaData;
    private final SecurityContextRepository securityContextRepository;
    @Setter
    private UserRepository userRepository;
    private final UserLoginRepository userLoginRepository;
    private final List<String> accountLinkingContextClassReferences;
    private final GeoLocation geoLocation;

    private final int rememberMeMaxAge;
    private final int tiqrCookieMaxAge;
    private final boolean secureCookie;
    private final String magicLinkUrl;
    private final MailBox mailBox;
    @Setter
    @Getter
    private Manage manage;
    private final ExecutorService executor;
    private final int nudgeAppDays;
    private final int nudgeAppDelayDays;
    private final int rememberMeQuestionAskedDays;
    private final long expiryNonValidatedDurationDays;
    private final long ssoMFADurationSeconds;
    private final String mobileAppROEntityId;
    private final boolean featureDefaultRememberMe;
    private final boolean featureDefaultAffiliateEmail;
    private final boolean featureUseApp;
    private final boolean featureUseGlobalUid;
    private final List<String> forceGlobalUidEntities;
    private final String defaultAffiliateEmailDomain;
    private final DefaultSAMLService samlService;
    private final CookieValueEncoder cookieValueEncoder;
    private final NotificationsService notificationsService;
    private AccountBlockGuard accountBlockGuard;

    public GuestIdpAuthenticationRequestFilter(String loginGuiRedirectUrl,
                                               Manage manage,
                                               AuthenticationRequestRepository authenticationRequestRepository,
                                               UserRepository userRepository,
                                               UserLoginRepository userLoginRepository,
                                               GeoLocation geoLocation,
                                               int rememberMeMaxAge,
                                               int tiqrCookieMaxAge,
                                               int nudgeAppDays,
                                               int nudgeAppDelayDays,
                                               int rememberMeQuestionAskedDays,
                                               boolean secureCookie,
                                               String magicLinkUrl,
                                               MailBox mailBox,
                                               long expiryNonValidatedDurationDays,
                                               long ssoMFADurationSeconds,
                                               String mobileAppROEntityId,
                                               boolean featureDefaultRememberMe,
                                               boolean featureDefaultAffiliateEmail,
                                               boolean featureUseApp,
                                               boolean featureUseGlobalUid,
                                               List<String> forceGlobalUidEntities,
                                               String defaultAffiliateEmailDomain,
                                               SAMLConfiguration configuration,
                                               IdentityProviderMetaData identityProviderMetaData,
                                               CookieValueEncoder cookieValueEncoder,
                                               SecurityContextRepository securityContextRepository,
                                               AccountBlockGuard accountBlockGuard,
                                               NotificationsService notificationsService) {
        this.notificationsService = notificationsService;
        this.cookieValueEncoder = cookieValueEncoder;
        this.accountBlockGuard = accountBlockGuard;
        this.ssoSamlRequestMatcher = PathPatternRequestMatcher.withDefaults().matcher("/saml/guest-idp/SSO/**");
        this.magicSamlRequestMatcher = PathPatternRequestMatcher.withDefaults().matcher("/saml/guest-idp/magic/**");
        this.continueAfterLoginSamlRequestMatcher = PathPatternRequestMatcher.withDefaults().matcher("/saml/guest-idp/continue/**");
        this.metaDataSamlRequestMatcher = PathPatternRequestMatcher.withDefaults().matcher("/saml/guest-idp/metadata/**");
        this.loginGuiRedirectUrl = loginGuiRedirectUrl;
        this.manage = manage;
        this.authenticationRequestRepository = authenticationRequestRepository;
        this.userRepository = userRepository;
        this.userLoginRepository = userLoginRepository;
        this.geoLocation = geoLocation;
        this.accountLinkingContextClassReferences = ACR.allAccountLinkingContextClassReferences();
        this.rememberMeMaxAge = rememberMeMaxAge;
        this.tiqrCookieMaxAge = tiqrCookieMaxAge;
        this.nudgeAppDays = nudgeAppDays;
        this.nudgeAppDelayDays = nudgeAppDelayDays;
        this.rememberMeQuestionAskedDays = rememberMeQuestionAskedDays;
        this.secureCookie = secureCookie;
        this.magicLinkUrl = magicLinkUrl;
        this.mailBox = mailBox;
        this.expiryNonValidatedDurationDays = expiryNonValidatedDurationDays;
        this.ssoMFADurationSeconds = ssoMFADurationSeconds;
        this.mobileAppROEntityId = mobileAppROEntityId;
        this.featureDefaultRememberMe = featureDefaultRememberMe;
        this.featureDefaultAffiliateEmail = featureDefaultAffiliateEmail;
        this.featureUseApp = featureUseApp;
        this.featureUseGlobalUid = featureUseGlobalUid;
        this.forceGlobalUidEntities = forceGlobalUidEntities;
        this.defaultAffiliateEmailDomain = defaultAffiliateEmailDomain;
        this.samlService = new DefaultSAMLService(configuration);
        this.executor = Executors.newSingleThreadExecutor();
        this.identityProviderMetaData = identityProviderMetaData;
        this.securityContextRepository = securityContextRepository;
    }

    //This filter is instantiated manually (not a Spring bean), so its executor is not shut down automatically -
    //without this, its non-daemon thread keeps every JVM that creates this filter (e.g. tests) alive indefinitely
    public void shutdown() {
        this.executor.shutdown();
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain) throws ServletException, IOException {
        if (this.ssoSamlRequestMatcher.matches(request)) {
            LOG.debug("Starting SSO filter");
            this.sso(request, response);
            return;
        } else if (this.magicSamlRequestMatcher.matches(request)) {
            LOG.debug("Starting magic filter");
            this.magic(request, response);
            return;
        } else if (this.continueAfterLoginSamlRequestMatcher.matches(request)) {
            LOG.debug("Starting continue after login filter");
            this.continueAfterLogin(request, response);
            return;
        } else if (this.metaDataSamlRequestMatcher.matches(request)) {
            LOG.debug("Starting metadata filter");
            this.metaData(response);
            return;
        }
        filterChain.doFilter(request, response);
    }

    private void sso(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String samlRequest = request.getParameter("SAMLRequest");
        String relayState = request.getParameter("RelayState");

        if (!StringUtils.hasText(samlRequest)) {
            //prevent null-pointer and drop-dead
            return;
        }
        if (!HttpMethod.GET.name().equalsIgnoreCase(request.getMethod())) {
            throw new IllegalArgumentException("Only GET redirect are support. Not: " + request.getMethod());
        }
        //Verifies the HTTP-Redirect signature (SigAlg / Signature) if present - and requires it if
        //feature.requires_signed_authn_request - over the raw query string. The Issuer and the RequesterID's are
        //only trustworthy for e.g. account blocks if the signature is required. Duplicate SAML parameters are rejected,
        //so the RelayState read above is the signed one.
        AuthnRequest authnRequest = this.samlService.parseAuthnRequestRedirectBinding(request.getQueryString());

        String requesterEntityId = requesterId(authnRequest);
        String issuer = authnRequest.getIssuer().getValue();

        List<String> authenticationContextClassReferenceValues = getAuthenticationContextClassReferenceValues(authnRequest);
        boolean accountLinkingRequired = ACR.containsAnyAcr(authenticationContextClassReferenceValues, this.accountLinkingContextClassReferences);
        boolean mfaProfileRequired = ACR.containsMfaAcr(authenticationContextClassReferenceValues);

        SamlAuthenticationRequest samlAuthenticationRequest = new SamlAuthenticationRequest(
                authnRequest.getID(),
                issuer,
                authnRequest.getAssertionConsumerServiceURL(),
                relayState,
                StringUtils.hasText(requesterEntityId) ? requesterEntityId : "",
                accountLinkingRequired,
                mfaProfileRequired,
                authenticationContextClassReferenceValues
        );

        Optional<Cookie> rememberMeCookieOptional = cookieByName(request, GUEST_IDP_REMEMBER_ME_COOKIE_NAME);
        Optional<User> userRememberedOptional = rememberMeCookieOptional.map(this::userFromCookie).flatMap(identity());

        Optional<User> userFromAuthentication = userFromAuthentication();

        User previousAuthenticatedUser = userRememberedOptional.orElse(userFromAuthentication.orElse(null));

        String serviceName = this.manage.getServiceName(request, samlAuthenticationRequest);

        // Use the returned instance for further operations as the save operation has added the _id
        samlAuthenticationRequest.setServiceName(serviceName);
        samlAuthenticationRequest.setRequesterEntityIds(requesterIds(authnRequest));
        //Remember the GUI for callbacks from external parties, that do not arrive on the host of the GUI
        samlAuthenticationRequest.setGuiRedirectUrl(loginGuiRedirectUrl);
        samlAuthenticationRequest = authenticationRequestRepository.save(samlAuthenticationRequest);

        //The user must see - and dismiss - the outstanding notifications in the login GUI, so no SSO
        if (previousAuthenticatedUser != null && !authnRequest.isForceAuthn() && !hasOutstandingNotifications(request)) {
            boolean applySsoMfa = isApplySsoMfa();
            if ((!applySsoMfa && mfaProfileRequired) || (accountLinkingRequired && !isUserVerifiedByInstitution(previousAuthenticatedUser,
                    authenticationContextClassReferenceValues))) {
                boolean hasStudentAffiliation = hasRequiredStudentAffiliation((previousAuthenticatedUser.allEduPersonAffiliations()));
                String explanation = ACR.explanationKeyWord(authenticationContextClassReferenceValues, hasStudentAffiliation);
                samlAuthenticationRequest.setUserId(previousAuthenticatedUser.getId());
                //The user is already authenticated by an existing session or remember-me cookie
                samlAuthenticationRequest.markUserAuthenticated();
                samlAuthenticationRequest.setHash(hash());
                authenticationRequestRepository.save(samlAuthenticationRequest);
                addBrowserIdentificationCookie(response);
                String redirect = "/stepup/";
                String mfa = "";
                if (mfaProfileRequired) {
                    List<String> loginOptions = previousAuthenticatedUser.loginOptions();
                    if (loginOptions.contains(LoginOptions.APP.getValue())) {
                        redirect = "/" + LoginOptions.APP.getValue().toLowerCase() + "/";
                        mfa = "&mfa=true";
                    } else {
                        redirect = "/" + loginOptions.getFirst().toLowerCase() + "/";
                    }
                }
                String location = loginGuiRedirectUrl + redirect + samlAuthenticationRequest.getId()
                        + "?explanation=" + explanation + mfa;
                response.sendRedirect(location);
            } else {
                sendAssertion(request, response, samlAuthenticationRequest, previousAuthenticatedUser);
            }
        } else {
            addBrowserIdentificationCookie(response);
            Optional<Cookie> optionalCookie = cookieByName(request, REGISTER_MODUS_COOKIE_NAME);

            LOG.debug("Cookie REGISTER_MODUS_COOKIE_NAME is: " + optionalCookie.map(Cookie::getValue).orElse("Null"));

            String stepUp = accountLinkingRequired ? "&stepup=true" : "";
            String mfa = mfaProfileRequired ? "&mfa=true" : "";
            String preferMagicLink = this.nudgeMagicLink(authnRequest) ? "&magicLink=true" : "";
            String separator = (accountLinkingRequired || mfaProfileRequired || StringUtils.hasText(preferMagicLink)) ? "?n=1" : "";
            String path = optionalCookie.map(c -> "/request/").orElse("/login/");
            String location = loginGuiRedirectUrl + path + samlAuthenticationRequest.getId() +
                    separator + stepUp + mfa + preferMagicLink;

            //Remove register cookie, as it has served its purpose
            Cookie registerCookie = new Cookie(REGISTER_MODUS_COOKIE_NAME, "");
            registerCookie.setMaxAge(0);
            response.addCookie(registerCookie);

            response.sendRedirect(location);
        }
    }

    private boolean hasOutstandingNotifications(HttpServletRequest request) {
        return !notificationsService.outstandingNotifications(ClientId.EDUID_LOGIN,
                cookieByName(request, NotificationsService.DISMISSED_NOTIFICATIONS_COOKIE_NAME)).isEmpty();
    }

    private boolean isApplySsoMfa() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof UserAuthenticationToken userAuthenticationToken) {
            long createdAt = userAuthenticationToken.getCreatedAt();
            boolean mfaRole = userAuthenticationToken.getAuthorities().stream().anyMatch(auth -> auth.getAuthority().equals(ROLE_MFA));
            return mfaRole && (System.currentTimeMillis() - createdAt) < (ssoMFADurationSeconds * 1000);
        }
        return false;
    }

    public boolean isUserVerifiedByInstitution(User user, List<String> authenticationContextClassReferenceValues) {
        authenticationContextClassReferenceValues = authenticationContextClassReferenceValues == null ?
                Collections.emptyList() : authenticationContextClassReferenceValues;
        List<LinkedAccount> linkedAccounts = user.getLinkedAccounts();
        List<ExternalLinkedAccount> externalLinkedAccounts = user.getExternalLinkedAccounts();
        if (CollectionUtils.isEmpty(linkedAccounts) && CollectionUtils.isEmpty(externalLinkedAccounts)) {
            return false;
        }
        Instant now = new Date().toInstant();
        boolean validateNamesExternalAcr = ACR.containsAcr(authenticationContextClassReferenceValues, ACR.VALIDATE_NAMES_EXTERNAL);
        if (validateNamesExternalAcr) {
            //We don't support multiple ACR's being enforced all, we pick the most rigid one
            return externalLinkedAccounts.stream()
                    .anyMatch(externalLinkedAccount -> externalLinkedAccount.getExpiresAt().toInstant().isAfter(now) &&
                            !Verification.Ongeverifieerd.equals(externalLinkedAccount.getVerification()));
        }
        boolean validatedName = hasValidatedName(user);

        boolean validatedNameACR = ACR.containsAcr(authenticationContextClassReferenceValues, ACR.VALIDATE_NAMES);
        List<LinkedAccount> nonExpiredLinkedAccounts = linkedAccounts.stream()
                .filter(linkedAccount -> {
                    Instant expiresAt = linkedAccount.getExpiresAt().toInstant();
                    //Non-validated name ACR's expire much sooner than ACR.VALIDATE_NAMES
                    if (!validatedNameACR) {
                        expiresAt = linkedAccount.getCreatedAt().toInstant().plus(expiryNonValidatedDurationDays, ChronoUnit.DAYS);
                    }
                    return now.isBefore(expiresAt);
                }).collect(toList());
        List<ExternalLinkedAccount> nonExpiredExternalLinkedAccounts = externalLinkedAccounts.stream()
                .filter(externalLinkedAccount -> {
                    Instant expiresAt = externalLinkedAccount.getExpiresAt().toInstant();
                    return now.isBefore(expiresAt);
                }).collect(toList());
        boolean atLeastOneNotExpired = !CollectionUtils.isEmpty(nonExpiredLinkedAccounts) || !CollectionUtils.isEmpty(nonExpiredExternalLinkedAccounts);
        boolean hasRequiredStudentAffiliation = !ACR.containsAcr(authenticationContextClassReferenceValues, ACR.AFFILIATION_STUDENT) ||
                nonExpiredLinkedAccounts.stream()
                        .anyMatch(linkedAccount -> hasRequiredStudentAffiliation(linkedAccount.getEduPersonAffiliations()));
        boolean hasValidatedNames = !ACR.containsAcr(authenticationContextClassReferenceValues, ACR.VALIDATE_NAMES) ||
                validatedName;
        boolean linkedInstitutionMissing = ACR.containsAcr(authenticationContextClassReferenceValues, ACR.LINKED_INSTITUTION) &&
                nonExpiredLinkedAccounts.isEmpty();
        return atLeastOneNotExpired && hasRequiredStudentAffiliation && hasValidatedNames && !linkedInstitutionMissing &&
                hasRequiredIapAssurance(user, authenticationContextClassReferenceValues);
    }

    public static boolean hasRequiredIapAssurance(User user, List<String> authenticationContextClassReferenceValues) {
        boolean highRequired = ACR.containsAcr(authenticationContextClassReferenceValues, ACR.IAP_HIGH);
        boolean mediumRequired = ACR.containsAcr(authenticationContextClassReferenceValues, ACR.IAP_MEDIUM);
        if (!highRequired && !mediumRequired) {
            return true;
        }
        //Any linked account may satisfy the requested level, not only the preferred one
        List<String> assurances = eduPersonAssurances(user, false);
        if (highRequired) {
            return assurances.contains(ACR.IAP_HIGH);
        }
        return assurances.contains(ACR.IAP_MEDIUM);
    }

    public static boolean hasValidatedName(User user) {
        return user.getLinkedAccounts().stream().anyMatch(LinkedAccount::areNamesValidated) ||
                user.getExternalLinkedAccounts().stream().anyMatch(ExternalLinkedAccount::areNamesValidated);
    }

    public static boolean hasValidatedExternalName(User user) {
        return user.getExternalLinkedAccounts().stream().anyMatch(ExternalLinkedAccount::areNamesValidated);
    }


    public static boolean hasRequiredStudentAffiliation(List<String> affiliations) {
        return !CollectionUtils.isEmpty(affiliations) && affiliations.stream()
                .anyMatch(affiliation -> affiliation.toLowerCase().contains("student"));
    }

    private List<String> getAuthenticationContextClassReferenceValues(AuthnRequest authenticationRequest) {
        RequestedAuthnContext requestedAuthnContext = authenticationRequest.getRequestedAuthnContext();
        if (requestedAuthnContext == null) {
            return Collections.emptyList();
        }
        List<AuthnContextClassRef> authnContextClassRefs = requestedAuthnContext.getAuthnContextClassRefs();
        return authnContextClassRefs.stream()
                .map(XSURI::getURI)
                .collect(toList());
    }

    private Optional<User> userFromCookie(Cookie remembered) {
        LOG.debug("Returning user from rememberMe cookie");
        return authenticationRequestRepository.findByRememberMeValue(remembered.getValue())
                .map(req -> userRepository.findById(req.getUserId())).flatMap(identity());
    }

    private Optional<User> userFromAuthentication() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        LOG.debug("Attempting user authentication from security context: " + authentication);
        if (authentication != null && authentication.isAuthenticated() && authentication instanceof UsernamePasswordAuthenticationToken) {
            //The user from the mongodb session possible contains the "@" dot replacement - need to refetch to prevent this
            User user = (User) authentication.getPrincipal();
            return userRepository.findById(user.getId());
        }
        return Optional.empty();
    }

    private void addBrowserIdentificationCookie(HttpServletResponse response) {
        response.setHeader("Set-Cookie", BROWSER_SESSION_COOKIE_NAME + "=true; SameSite=Lax" + (secureCookie ? "; Secure" : ""));
    }

    private String requesterId(AuthnRequest authenticationRequest) {
        Issuer issuer = authenticationRequest.getIssuer();
        String issuerValue = issuer != null ? issuer.getValue() : "";
        Scoping scoping = authenticationRequest.getScoping();
        List<RequesterID> requesterIDS = scoping != null ? scoping.getRequesterIDs() : null;
        return CollectionUtils.isEmpty(requesterIDS) ? issuerValue : requesterIDS.getFirst().getURI();
    }

    /**
     * All RequesterID's of the Scoping, a request can be proxied by multiple parties
     */
    private List<String> requesterIds(AuthnRequest authenticationRequest) {
        Scoping scoping = authenticationRequest.getScoping();
        List<RequesterID> requesterIDS = scoping != null ? scoping.getRequesterIDs() : null;
        return CollectionUtils.isEmpty(requesterIDS) ? new ArrayList<>() : requesterIDS.stream()
                .map(RequesterID::getURI)
                .filter(StringUtils::hasText)
                .collect(Collectors.toCollection(ArrayList::new));
    }

    private boolean nudgeMagicLink(AuthnRequest authenticationRequest) {
        Scoping scoping = authenticationRequest.getScoping();
        List<RequesterID> requesterIDS = scoping != null ? scoping.getRequesterIDs() : null;
        return !CollectionUtils.isEmpty(requesterIDS) && requesterIDS.stream()
                .anyMatch(requesterID -> this.mobileAppROEntityId.equalsIgnoreCase(requesterID.getURI()));
    }

    private void magic(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String hash = request.getParameter("h");
        if (!StringUtils.hasText(hash)) {
            //Log all headers to verify / confirm that this is a prefetch
            Map<String, String> headerMap = Collections.list(request.getHeaderNames()).stream()
                    .collect(toMap(headerName -> headerName, request::getHeader));
            LOG.warn("Magic endpoint without 'h' parameter. Headers: " + headerMap);

            response.sendRedirect(loginGuiRedirectUrl + "/expired");
            return;
        }
        Optional<SamlAuthenticationRequest> optionalSamlAuthenticationRequest = authenticationRequestRepository.findByHash(hash);
        if (optionalSamlAuthenticationRequest.isEmpty()) {
            response.sendRedirect(loginGuiRedirectUrl + "/expired");
            return;
        }
        SamlAuthenticationRequest samlAuthenticationRequest = optionalSamlAuthenticationRequest.get();
        String userId = samlAuthenticationRequest.getUserId();
        User user = userRepository.findById(userId).orElseThrow(() -> new UserNotFoundException(userId));

        //The hash is only handed out after successful verification of a code, password, passkey or the app
        if (!samlAuthenticationRequest.isUserAuthenticated()) {
            samlAuthenticationRequest.markUserAuthenticated();
            samlAuthenticationRequest = authenticationRequestRepository.save(samlAuthenticationRequest);
        }

        List<String> authenticationContextClassReferences = samlAuthenticationRequest.getAuthenticationContextClassReferences();
        boolean accountLinkingRequired = samlAuthenticationRequest.isAccountLinkingRequired() &&
                !this.isUserVerifiedByInstitution(user, authenticationContextClassReferences);

        String charSet = Charset.defaultCharset().name();

        boolean hasStudentAffiliation = hasRequiredStudentAffiliation(user.allEduPersonAffiliations());
        String explanation = ACR.explanationKeyWord(authenticationContextClassReferences, hasStudentAffiliation);

        String force = request.getParameter("force");
        if (accountLinkingRequired && StepUpStatus.NONE.equals(samlAuthenticationRequest.getSteppedUp()) && !StringUtils.hasText(force)) {
            response.sendRedirect(loginGuiRedirectUrl + "/stepup/" + samlAuthenticationRequest.getId()
                    + "?explanation=" + explanation);
            return;
        }
        if (samlAuthenticationRequest.isMfaProfileRequired() && !samlAuthenticationRequest.isTiqrFlow() && !StringUtils.hasText(force)) {
            response.sendRedirect(loginGuiRedirectUrl + "/app-required?h=" + hash +
                    "&redirect=" + URLEncoder.encode(this.magicLinkUrl, charSet));
            return;
        }

        Optional<Cookie> optionalCookie = cookieByName(request, BROWSER_SESSION_COOKIE_NAME);
        if (optionalCookie.isEmpty() && !samlAuthenticationRequest.isOneTimeLoginCodeFlow()) {
            samlAuthenticationRequest.setLoginStatus(LoginStatus.LOGGED_IN_DIFFERENT_DEVICE);
            samlAuthenticationRequest.setVerificationCode(VerificationCodeGenerator.generate());
            if (incrementVerificationCodeRetry(samlAuthenticationRequest)) {
                response.sendRedirect(loginGuiRedirectUrl + "/max-attempts");
                return;
            }
            mailBox.sendVerificationCode(user, samlAuthenticationRequest.getVerificationCode());
            response.sendRedirect(loginGuiRedirectUrl + "/success");
            return;
        }

        boolean proceed = checkStepUp(response, request, hash, samlAuthenticationRequest, user, charSet, explanation);
        if (!proceed) {
            return;
        }

        samlAuthenticationRequest.setLoginStatus(LoginStatus.LOGGED_IN_SAME_DEVICE);
        doSendAssertion(request, response, samlAuthenticationRequest, user);
    }

    private boolean incrementVerificationCodeRetry(SamlAuthenticationRequest samlAuthenticationRequest) {
        int retryVerificationCode = samlAuthenticationRequest.getRetryVerificationCode();
        samlAuthenticationRequest.setRetryVerificationCode(retryVerificationCode + 1);
        authenticationRequestRepository.save(samlAuthenticationRequest);
        return retryVerificationCode > 2;
    }

    private boolean checkStepUp(HttpServletResponse response, HttpServletRequest request, String hash,
                                SamlAuthenticationRequest samlAuthenticationRequest, User user, String charSet,
                                String explanation) throws IOException {
        boolean inStepUpFlow = StepUpStatus.IN_STEP_UP.equals(samlAuthenticationRequest.getSteppedUp());

        boolean hasStudentAffiliation = hasRequiredStudentAffiliation(user.allEduPersonAffiliations());

        List<String> authenticationContextClassReferences = samlAuthenticationRequest.getAuthenticationContextClassReferences();
        boolean missingStudentAffiliation = ACR.containsAcr(authenticationContextClassReferences, ACR.AFFILIATION_STUDENT) &&
                !hasStudentAffiliation;
        boolean missingValidName = ACR.containsAcr(authenticationContextClassReferences, ACR.VALIDATE_NAMES) &&
                !hasValidatedName(user);
        Instant now = new Date().toInstant();
        boolean missingLinkedInstitution = ACR.containsAcr(authenticationContextClassReferences, ACR.LINKED_INSTITUTION) &&
                (CollectionUtils.isEmpty(user.getLinkedAccounts()) || user.getLinkedAccounts().stream()
                        .allMatch(linkedAccount -> now.isAfter(linkedAccount.getExpiresAt().toInstant())));

        boolean missingIapAssurance = !hasRequiredIapAssurance(user, authenticationContextClassReferences);

        if (user.isNewUser()) {
            user.setNewUser(false);
            userRepository.save(user);

            logWithContext(user, "add", "account", LOG, "Saving user after new registration and magic link");
            mailBox.sendAccountConfirmation(user);

            if (inStepUpFlow) {
                finishStepUp(samlAuthenticationRequest);
            }
            if (missingStudentAffiliation || missingValidName || missingLinkedInstitution || missingIapAssurance) {
                //When we send the assertion, EB stops the flow, but this will be fixed upstream
                return true;
            }
            if (samlAuthenticationRequest.isTiqrFlow()) {
                return true;
            }
            //we don't redirect the user to the nudge app page anymore
            String url = loginGuiRedirectUrl + "/request-success?h=" + hash +
                    "&redirect=" + URLEncoder.encode(this.magicLinkUrl, charSet);
            response.sendRedirect(url);
            return false;
        } else if (inStepUpFlow) {
            finishStepUp(samlAuthenticationRequest);
            if (missingStudentAffiliation || missingValidName || missingLinkedInstitution || missingIapAssurance) {
                //When we send the assertion, EB stops the flow, but this will be fixed upstream
                return true;
            }
            boolean externalNameValidation = ACR.containsAcr(authenticationContextClassReferences, ACR.VALIDATE_NAMES_EXTERNAL);
            String path = externalNameValidation ? "confirm-external-stepup" : "confirm-stepup";
            response.sendRedirect(loginGuiRedirectUrl + "/" + path + "?h=" + hash +
                    "&redirect=" + URLEncoder.encode(this.magicLinkUrl, charSet) +
                    "&explanation=" + explanation +
                    "&ref=" + user.getId());
            return false;
        } else if (this.featureUseApp &&
                !samlAuthenticationRequest.isPasswordOrWebAuthnFlow() && !samlAuthenticationRequest.isTiqrFlow() &&
                !user.loginOptions().contains(LoginOptions.APP.getValue()) &&
                user.nudgeToApp(nudgeAppDays, nudgeAppDelayDays)) {
            userRepository.save(user);

            //Nudge user to use the app
            String url = loginGuiRedirectUrl + "/confirm?h=" + hash +
                    "&redirect=" + URLEncoder.encode(this.magicLinkUrl, charSet) +
                    "&new=false";
            response.sendRedirect(url);
            return false;
        } else if (!this.featureDefaultRememberMe && !samlAuthenticationRequest.isRememberMeQuestionAsked()) {
            samlAuthenticationRequest.setRememberMeQuestionAsked(true);
            authenticationRequestRepository.save(samlAuthenticationRequest);
            if (cookieByName(request, REMEMBER_ME_QUESTION_ASKED_COOKIE_NAME).isPresent()) {
                return true;
            }
            addRememberMeQuestionAskedCookie(response);
            String url = loginGuiRedirectUrl + "/remember?h=" + hash +
                    "&redirect=" + URLEncoder.encode(this.magicLinkUrl, charSet);
            response.sendRedirect(url);
            return false;
        }
        return true;
    }

    private void continueAfterLogin(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String id = request.getParameter("id");
        Optional<SamlAuthenticationRequest> optionalSamlAuthenticationRequest = authenticationRequestRepository.findById(id);
        if (optionalSamlAuthenticationRequest.isEmpty()) {
            response.sendRedirect(loginGuiRedirectUrl + "/expired");
            return;
        }
        SamlAuthenticationRequest samlAuthenticationRequest = optionalSamlAuthenticationRequest.get();
        String verificationCode = request.getParameter("verificationCode");
        if (!StringUtils.hasText(verificationCode) || !verificationCode.equals(samlAuthenticationRequest.getVerificationCode())) {
            if (incrementVerificationCodeRetry(samlAuthenticationRequest)) {
                response.sendRedirect(loginGuiRedirectUrl + "/max-attempts");
                return;
            }
            String currentUrl = URLDecoder.decode(request.getParameter("currentUrl"), Charset.defaultCharset());
            response.sendRedirect(currentUrl + "&mismatch=true");
            return;
        }
        if (samlAuthenticationRequest.getLoginStatus().equals(LoginStatus.NOT_LOGGED_IN)) {
            response.sendRedirect(loginGuiRedirectUrl + "/expired");
            return;
        }
        String userId = samlAuthenticationRequest.getUserId();
        User user = userRepository.findById(userId).orElseThrow(() -> new UserNotFoundException(userId));

        String charSet = Charset.defaultCharset().name();
        boolean hasStudentAffiliation = hasRequiredStudentAffiliation(user.allEduPersonAffiliations());
        List<String> authenticationContextClassReferences = samlAuthenticationRequest.getAuthenticationContextClassReferences();
        String explanation = ACR.explanationKeyWord(authenticationContextClassReferences, hasStudentAffiliation);

        boolean proceed = this.checkStepUp(response, request, samlAuthenticationRequest.getHash(), samlAuthenticationRequest, user, charSet, explanation);
        if (!proceed) {
            return;
        }
        doSendAssertion(request, response, samlAuthenticationRequest, user);
    }

    private void doSendAssertion(HttpServletRequest request,
                                 HttpServletResponse response,
                                 SamlAuthenticationRequest samlAuthenticationRequest,
                                 User user) throws IOException {
        //ensure the magic link can't be used twice
        samlAuthenticationRequest.setHash(null);

        LOG.debug(String.format("Disabling SAML authentication request after login by %s ", user.getUsername()));

        authenticationRequestRepository.save(samlAuthenticationRequest);

        //We support SSO for MFA, we must mark the authentication with a timestamp and an extra role
        boolean mfaProfileRequired = samlAuthenticationRequest.isMfaProfileRequired();
        Collection<? extends GrantedAuthority> authorities = user.getAuthorities();
        if (mfaProfileRequired && samlAuthenticationRequest.isTiqrFlow()) {
            authorities = List.of(new SimpleGrantedAuthority(ROLE_MFA), authorities.iterator().next());
        }
        UserAuthenticationToken authentication = new UserAuthenticationToken(user, null,
                authorities);
        SecurityContextHolder.getContext().setAuthentication(authentication);
        //New in Spring security 6.x,
        // See https://docs.spring.io/spring-security/reference/5.8/migration/servlet/session-management.html#_require_explicit_saving_of_securitycontextrepository
        this.securityContextRepository.saveContext(SecurityContextHolder.getContext(), request, response);

        if (this.featureDefaultRememberMe) {
            LOG.info(String.format("Remember me functionality activated for %s ", user.getUsername()));
            addRememberMeCookie(response, samlAuthenticationRequest);
        }
        if (samlAuthenticationRequest.isTiqrFlow()) {
            LOG.info(String.format("Tiqr flow authenticated for %s ", user.getUsername()));
            addTiqrCookie(response, user);
        }
        sendAssertion(request, response, samlAuthenticationRequest, user);
    }

    /**
     * Stops the flow - no assertion is sent back - if an institution has blocked the user for the requested service,
     * and shows the user the information about the block. The user stays logged in, the account is only blocked for
     * the services of the institution.
     */
    private boolean blockedByInstitution(HttpServletResponse response,
                                         SamlAuthenticationRequest samlAuthenticationRequest,
                                         User user) throws IOException {
        if (accountBlockGuard == null) {
            return false;
        }
        Optional<String> blockingInstitution = accountBlockGuard.blockingInstitution(user, samlAuthenticationRequest);
        if (blockingInstitution.isEmpty()) {
            return false;
        }
        LOG.info(String.format("User %s is blocked by institution %s for service %s",
                user.getUsername(), blockingInstitution.get(), samlAuthenticationRequest.getRequesterEntityId()));
        samlAuthenticationRequest.setBlockedInstitutionGuid(blockingInstitution.get());
        //Ensure the magic link can't be used to continue the flow
        samlAuthenticationRequest.setHash(null);
        authenticationRequestRepository.save(samlAuthenticationRequest);
        response.sendRedirect(loginGuiRedirectUrl + "/blocked/" + samlAuthenticationRequest.getId());
        return true;
    }

    private void finishStepUp(SamlAuthenticationRequest samlAuthenticationRequest) {
        samlAuthenticationRequest.setSteppedUp(StepUpStatus.FINISHED_STEP_UP);
        authenticationRequestRepository.save(samlAuthenticationRequest);
    }

    private void addRememberMeCookie(HttpServletResponse response, SamlAuthenticationRequest samlAuthenticationRequest) {
        Cookie cookie = new Cookie(GUEST_IDP_REMEMBER_ME_COOKIE_NAME, samlAuthenticationRequest.getRememberMeValue());
        cookie.setMaxAge(rememberMeMaxAge);
        cookie.setSecure(secureCookie);
        cookie.setHttpOnly(true);
        response.addCookie(cookie);
    }

    private void addTiqrCookie(HttpServletResponse response, User user) {
        Cookie cookie = new Cookie(TIQR_COOKIE_NAME, this.cookieValueEncoder.encode(user.getUsername()));
        cookie.setMaxAge(tiqrCookieMaxAge);
        cookie.setSecure(secureCookie);
        cookie.setHttpOnly(true);
        cookie.setPath("/");
        response.addCookie(cookie);
    }

    private void addRememberMeQuestionAskedCookie(HttpServletResponse response) {
        Cookie cookie = new Cookie(REMEMBER_ME_QUESTION_ASKED_COOKIE_NAME, Boolean.TRUE.toString());
        cookie.setMaxAge(rememberMeQuestionAskedDays * 60 * 60 * 24);
        cookie.setSecure(secureCookie);
        cookie.setHttpOnly(true);
        cookie.setPath("/");
        response.addCookie(cookie);
    }

    private void addTrackingCookie(HttpServletRequest request, HttpServletResponse response, User user) {
        Optional<Cookie> optionalCookie = cookieByName(request, TRACKING_DEVICE_COOKIE_NAME);
        boolean existingUser = StringUtils.hasText(user.getTrackingUuid());
        if (!existingUser) {
            user.setTrackingUuid(UUID.randomUUID().toString());
            userRepository.save(user);
        }
        if (optionalCookie.isEmpty() || !user.getTrackingUuid().equalsIgnoreCase(optionalCookie.get().getValue())) {
            Cookie cookie = new Cookie(TRACKING_DEVICE_COOKIE_NAME, user.getTrackingUuid());
            cookie.setMaxAge(Integer.MAX_VALUE - 1);
            cookie.setSecure(secureCookie);
            cookie.setHttpOnly(true);
            response.addCookie(cookie);
            //can not pass HttpServletRequest to different thread
            Map<String, String> headers = Collections.list(request.getHeaderNames()).stream().collect(Collectors.toMap(s -> s, request::getHeader));
            headers.put("ipAddress", request.getRemoteAddr());
            //avoid delay due to InetAddress lookup
            executor.submit(() -> {
                UserLogin userLogin = new UserLogin(user, headers);
                String lookupAddress = userLogin.getLookupAddress();
                Optional<String> optionalLocation = geoLocation.findLocation(lookupAddress);
                optionalLocation.ifPresent(location -> userLogin.setIpLocation(location));
                userLoginRepository.save(userLogin);
                if (existingUser) {
                    mailBox.sendNewDevice(user, userLogin);
                }
            });
        }
    }

    private void sendAssertion(HttpServletRequest request,
                               HttpServletResponse response,
                               SamlAuthenticationRequest samlAuthenticationRequest,
                               User user) throws IOException {
        //At the very end of the flow, after all factors and steps, and also for users with an existing session
        if (blockedByInstitution(response, samlAuthenticationRequest, user)) {
            return;
        }
        String relayState = samlAuthenticationRequest.getRelayState();
        String requesterEntityId = samlAuthenticationRequest.getRequesterEntityId();

        List<String> authenticationContextClassReferences = samlAuthenticationRequest.getAuthenticationContextClassReferences();
        List<SAMLAttribute> attributes = attributes(user, requesterEntityId);

        boolean applySsoMfa = this.isApplySsoMfa();
        SAMLStatus samlStatus = SAMLStatus.SUCCESS;
        String optionalMessage = null;
        String authnContextClassRefValue = DefaultSAMLService.authnContextClassRefPassword;
        if (samlAuthenticationRequest.isAccountLinkingRequired()) {
            boolean hasStudentAffiliation = hasRequiredStudentAffiliation(user.allEduPersonAffiliations());

            //When we change the status of the response to NO_AUTH_CONTEXT EB stops the flow but this will be fixed upstream
            boolean missingStudentAffiliation = ACR.containsAcr(authenticationContextClassReferences, ACR.AFFILIATION_STUDENT) &&
                    !hasStudentAffiliation;
            boolean missingValidName = ACR.containsAcr(authenticationContextClassReferences, ACR.VALIDATE_NAMES) &&
                    !hasValidatedName(user);
            boolean missingExternalName = ACR.containsAcr(authenticationContextClassReferences, ACR.VALIDATE_NAMES_EXTERNAL) &&
                    !hasValidatedExternalName(user);
            Instant now = new Date().toInstant();
            boolean missingLinkedInstitution = ACR.containsAcr(authenticationContextClassReferences, ACR.LINKED_INSTITUTION) &&
                    (CollectionUtils.isEmpty(user.getLinkedAccounts()) || user.getLinkedAccounts().stream()
                            .allMatch(linkedAccount -> now.isAfter(linkedAccount.getExpiresAt().toInstant())));

            boolean missingIapAssurance = !hasRequiredIapAssurance(user, authenticationContextClassReferences);

            if (missingStudentAffiliation || missingValidName || missingExternalName || missingLinkedInstitution || missingIapAssurance) {
                if (missingValidName) {
                    optionalMessage = "The requesting service has indicated that the authenticated user is required to have a first_name and last_name." +
                            " Your institution has not provided those attributes.";
                } else if (missingExternalName) {
                    optionalMessage = "The requesting service has indicated that the authenticated user has verified their first_name and last_name." +
                            " Your identity is not verified by an external trusted party.";
                } else if (missingLinkedInstitution) {
                    optionalMessage = "The requesting service has indicated that the authenticated user has linked its account to an Institution." +
                            " Your identity is not verified by an external educational institution.";
                } else if (missingIapAssurance) {
                    optionalMessage = "The requesting service has indicated that the authenticated user is required to have a certain level of identity assurance." +
                            " Your institution has not provided the required assurance level.";
                } else {
                    optionalMessage = "The requesting service has indicated that the authenticated user is required to have an affiliation Student." +
                            " Your institution has not provided this affiliation.";
                }
                samlStatus = SAMLStatus.NO_AUTHN_CONTEXT;
            } else {
                authnContextClassRefValue = ACR.selectACR(authenticationContextClassReferences, hasStudentAffiliation);
            }
        } else if (!applySsoMfa && !CollectionUtils.isEmpty(authenticationContextClassReferences)) {
            optionalMessage = String.format("The specified authentication context requirements '%s' cannot be met by the responder.",
                    String.join(", ", authenticationContextClassReferences));
            samlStatus = SAMLStatus.NO_AUTHN_CONTEXT;
        }
        if (samlAuthenticationRequest.isMfaProfileRequired()) {
            if (samlAuthenticationRequest.isTiqrFlow() || applySsoMfa) {
                authnContextClassRefValue = ACR.selectACR(authenticationContextClassReferences, false);
            } else {
                optionalMessage = "The requesting service has indicated that a login with the eduID app is required to login.";
                samlStatus = SAMLStatus.NO_AUTHN_CONTEXT;
            }
        }
        if (!samlStatus.equals(SAMLStatus.SUCCESS)) {
            authnContextClassRefValue = DefaultSAMLService.authnContextClassRefUnspecified;
        }
        Optional<Cookie> optionalCookie = cookieByName(request, BROWSER_SESSION_COOKIE_NAME);
        optionalCookie.ifPresent(cookie -> {
            cookie.setMaxAge(0);
            response.addCookie(cookie);
        });
        //Tracking cookie for user's new device discovery
        this.addTrackingCookie(request, response, user);
        String loginMethod = samlAuthenticationRequest.isTiqrFlow() ? "tiqr" :
                samlAuthenticationRequest.isOneTimeLoginCodeFlow() ? "one_time_login_code" :
                        samlAuthenticationRequest.isPasswordOrWebAuthnFlow() ? "password" : "cookie";

        logLoginWithContext(user, loginMethod, true, LOG, "Successfully logged in with " + loginMethod,
                request, authnContextClassRefValue, authenticationContextClassReferences);

        this.samlService.sendResponse(
                samlAuthenticationRequest.getIssuer(),
                samlAuthenticationRequest.getRequestId(),
                user.getUid(),
                samlStatus,
                relayState,
                optionalMessage,
                authnContextClassRefValue,
                attributes,
                response
        );
    }

    protected List<SAMLAttribute> attributes(User user, String requesterEntityId) {
        List<LinkedAccount> linkedAccounts = safeSortedAffiliations(user);
        String givenName = user.getDerivedGivenName();
        String familyName = user.getDerivedFamilyName();
        String chosenName = user.getChosenName();
        if (!StringUtils.hasText(chosenName)) {
            chosenName = givenName;
            //Migrate at JIT as only users with linked-accounts were migrated in myconext.mongo.Migrations#migrateUsers
            user.setChosenName(chosenName);
        }
        //Corner-case, but can happen
        if (!StringUtils.hasText(givenName)) {
            givenName = chosenName;
        }
        String displayName = String.format("%s %s", chosenName, familyName);
        String eppn = user.getEduPersonPrincipalName();

        boolean forceGlobalUid = forceGlobalUidEntities != null && forceGlobalUidEntities.contains(requesterEntityId);

        String eduIDValue = user.computeEduIdForServiceProviderIfAbsent(requesterEntityId, manage);
        String uidValue;
        String eppnValue;
        if (featureUseGlobalUid || forceGlobalUid) {
            uidValue = user.getUid();
            eppnValue = eppn;
        } else {
            uidValue = eduIDValue;
            eppnValue = eduIDValue + "@" + user.getSchacHomeOrganization();
        }

        //we need a mutable list
        List<SAMLAttribute> attributes = new ArrayList<>(Arrays.asList(
                attribute("urn:mace:dir:attribute-def:cn", displayName),
                attribute("urn:mace:dir:attribute-def:displayName", displayName),
                attribute("urn:mace:dir:attribute-def:eduPersonPrincipalName", eppnValue),
                attribute("urn:oasis:names:tc:SAML:attribute:subject-id", eppn),
                attribute("urn:mace:dir:attribute-def:givenName", givenName),
                attribute("urn:mace:dir:attribute-def:mail", user.getEmail()),
                attribute("urn:mace:dir:attribute-def:sn", familyName),
                attribute("urn:mace:dir:attribute-def:uid", uidValue),
                attribute("urn:mace:terena.org:attribute-def:schacHomeOrganization", user.getSchacHomeOrganization())
        ));
        user.setLastLogin(System.currentTimeMillis());

        if (StringUtils.hasText(user.getPreferredLanguage())) {
            attributes.add(attribute("urn:mace:dir:attribute-def:preferredLanguage", user.getPreferredLanguage()));
        }

        attributes.add(attribute("urn:mace:eduid.nl:1.1", eduIDValue));
        if (user.getDerivedDateOfBirth() != null) {
            // https://wiki.refeds.org/display/STAN/SCHAC+Releases
            String dateOfBirth = DateTimeFormatter
                    .ofPattern("yyyyMMdd")
                    .withZone(ZoneId.systemDefault())
                    .format(user.getDerivedDateOfBirth().toInstant());
            attributes.add(attribute("urn:schac:attribute-def:schacDateOfBirth", dateOfBirth));
        }

        user.getAttributes()
                .forEach((key, values) ->
                        values.forEach(value -> attributes.add(attribute(key, value))));


        Instant now = Instant.now();
        //delete all affiliations for accounts that are older then expirationNonValidatedDurationDays
        linkedAccounts.stream()
                .filter(linkedAccount ->
                        linkedAccount.getCreatedAt().toInstant().plus(expiryNonValidatedDurationDays, ChronoUnit.DAYS).isBefore(now))
                .forEach(linkedAccount -> linkedAccount.setEduPersonAffiliations(new ArrayList<>()));
        //we need a mutable list
        List<String> scopedAffiliations = new ArrayList<>(linkedAccounts.stream()
                .map(linkedAccount -> linkedAccount.getEduPersonAffiliations().stream()
                        .map(affiliation -> affiliation.contains("@")
                                ? affiliation : String.format("%s@%s", affiliation, linkedAccount.getSchacHomeOrganization()))
                        .collect(toList()))
                .flatMap(Collection::stream)
                .distinct()
                .toList());
        if (this.featureDefaultAffiliateEmail) {
            LOG.debug(String.format("Default affiliate me functionality activated for %s ", user.getUsername()));
            scopedAffiliations.add(String.format("affiliate@%s", defaultAffiliateEmailDomain));
        }

        scopedAffiliations.forEach(aff -> attributes.add(attribute("urn:mace:dir:attribute-def:eduPersonScopedAffiliation", aff)));

        scopedAffiliations.stream()
                .map(affiliation -> affiliation.substring(0, affiliation.indexOf("@")))
                .distinct()
                .forEach(aff -> attributes.add(attribute("urn:mace:dir:attribute-def:eduPersonAffiliation", aff)));

        List<String> studentAffiliations = user.getExternalLinkedAccounts().stream()
                .map(ExternalLinkedAccount::getAffiliations)
                .filter(externalLinkedAccountAffiliations -> !CollectionUtils.isEmpty(externalLinkedAccountAffiliations))
                .flatMap(Collection::stream)
                .distinct()
                .toList();
        studentAffiliations.forEach(aff -> attributes.add(attribute("urn:mace:dir:attribute-def:eduPersonScopedAffiliation", aff)));
        if (!studentAffiliations.isEmpty() && attributes.stream()
                .noneMatch(samlAttribute -> samlAttribute.getName().equals("urn:mace:dir:attribute-def:eduPersonAffiliation") &&
                        samlAttribute.getValue().equals("student"))) {
            attributes.add(attribute("urn:mace:dir:attribute-def:eduPersonAffiliation", "student"));
        }
        List<String> eduPersonAssurances = eduPersonAssurances(user, true);
        eduPersonAssurances
                .forEach(eduPersonAssurance -> attributes.add(attribute("urn:mace:dir:attribute-def:eduPersonAssurance", eduPersonAssurance)));
        // lastLogin is updated, possible an new eduID value or deleted affiliations
        userRepository.save(user);
        return attributes;
    }

    /**
     * @param preferredOnly if true and the user prefers one specific linkedAccount, only that account's own assurance
     *                      is leading (the assurances released to the SP). If false, all linkedAccounts count
     *                      (checking whether the requested ACR can be met).
     */
    static List<String> eduPersonAssurances(User user, boolean preferredOnly) {
        //we need a mutable list
        List<LinkedAccount> linkedAccounts = user.getLinkedAccounts();
        //If the user prefers the name of one specific linkedAccount, then that account's own assurance is leading -
        //e.g. a IAP/high validated linkedAccount must not upgrade the assurance of a preferred IAP/medium linkedAccount
        Optional<LinkedAccount> preferredLinkedAccount = preferredOnly ? linkedAccounts.stream()
                .filter(LinkedAccount::isPreferred)
                .findFirst() : Optional.empty();
        List<String> eduPersonAssuranceIdP = preferredLinkedAccount
                .<List<LinkedAccount>>map(List::of)
                .orElse(linkedAccounts)
                .stream()
                .map(LinkedAccount::getEduPersonAssurances)
                .flatMap(Collection::stream)
                .map(String::toLowerCase)
                .toList();
        //we do not send the IdP original assurances to the SP
        List<String> eduPersonAssurances = new ArrayList<>();
        if (!linkedAccounts.isEmpty()) {
            if (eduPersonAssuranceIdP.stream().noneMatch(ass -> ass.startsWith("https://refeds.org/assurance/iap/"))) {
                eduPersonAssurances.add("https://refeds.org/assurance/IAP/medium");
                eduPersonAssurances.add("https://eduid.nl/validated/institution");
            } else if (eduPersonAssuranceIdP.stream().anyMatch(ass -> ass.equals("https://refeds.org/assurance/iap/high"))) {
                eduPersonAssurances.add("https://refeds.org/assurance/IAP/medium");
                eduPersonAssurances.add("https://refeds.org/assurance/IAP/high");
                eduPersonAssurances.add("https://eduid.nl/validated/institution");
            } else if (eduPersonAssuranceIdP.stream().anyMatch(ass -> ass.equals("https://refeds.org/assurance/iap/medium"))) {
                eduPersonAssurances.add("https://refeds.org/assurance/IAP/medium");
                eduPersonAssurances.add("https://eduid.nl/validated/institution");
            }
        }

        List<ExternalLinkedAccount> externalLinkedAccounts = user.getExternalLinkedAccounts();
        if (externalLinkedAccounts.stream().anyMatch(acc -> acc.getIdpScoping().equals(IdpScoping.idin))) {
            eduPersonAssurances.add("https://refeds.org/assurance/IAP/medium");
            eduPersonAssurances.add("https://refeds.org/assurance/IAP/high");
            eduPersonAssurances.add("https://eduid.nl/validated/bank");
        }
        if (externalLinkedAccounts.stream().anyMatch(acc -> acc.getIdpScoping().equals(IdpScoping.eherkenning))) {
            eduPersonAssurances.add("https://refeds.org/assurance/IAP/medium");
            eduPersonAssurances.add("https://refeds.org/assurance/IAP/high");
            eduPersonAssurances.add("https://eduid.nl/validated/eidas");
        }
        if (externalLinkedAccounts.stream().anyMatch(acc -> acc.getIdpScoping().equals(IdpScoping.serviceDesk))) {
            eduPersonAssurances.add("https://refeds.org/assurance/IAP/medium");
            eduPersonAssurances.add("https://refeds.org/assurance/IAP/high");
            eduPersonAssurances.add("https://eduid.nl/validated/servicedesk");
        }
        externalLinkedAccounts.stream()
                .filter(acc -> acc.getIdpScoping().equals(IdpScoping.studielink)
                        && acc.getVerification() != null && !acc.getVerification().equals(Verification.Ongeverifieerd))
                .findFirst()
                .ifPresent(acc -> {
                    eduPersonAssurances.add("https://refeds.org/assurance/IAP/medium");

                    if (acc.getVerification().equals(Verification.Geverifieerd)) {
                        eduPersonAssurances.add("https://refeds.org/assurance/IAP/high");
                        eduPersonAssurances.add("https://eduid.nl/validated/central-enrollment/G");
                    } else if (acc.getVerification().equals(Verification.Verifai)) {
                        eduPersonAssurances.add("https://eduid.nl/validated/central-enrollment/V");
                    } else if (acc.getVerification().equals(Verification.Decentraal)) {
                        eduPersonAssurances.add("https://eduid.nl/validated/central-enrollment/D");
                    }
                });
        eduPersonAssurances.addAll(List.of(
                "https://refeds.org/assurance",
                "https://refeds.org/assurance/ID/unique",
                "https://refeds.org/assurance/ID/eppn-unique-no-reassign",
                "https://refeds.org/assurance/IAP/low",
                "https://refeds.org/assurance/version/2",
                "https://eduid.nl/validated/email-validated"));
        return eduPersonAssurances.stream().distinct().toList();
    }

    private List<LinkedAccount> safeSortedAffiliations(User user) {
        List<LinkedAccount> linkedAccounts = user.linkedAccountsSorted();
        List<LinkedAccount> linkedAccountsEmptyAffiliations = linkedAccounts.stream()
                .filter(linkedAccount -> CollectionUtils.isEmpty(linkedAccount.getEduPersonAffiliations()))
                .toList();
        linkedAccountsEmptyAffiliations.forEach(linkedAccount -> linkedAccount.setEduPersonAffiliations(
                Collections.singletonList("affiliation@" + linkedAccount.getSchacHomeOrganization())));
        if (!linkedAccountsEmptyAffiliations.isEmpty()) {
            userRepository.save(user);
        }
        return user.linkedAccountsSorted();
    }

    private SAMLAttribute attribute(String name, String value) {
        return new SAMLAttribute(name, value);
    }

    private void metaData(HttpServletResponse servletResponse) throws IOException {
        servletResponse.setContentType("text/xml");
        servletResponse.setCharacterEncoding(UTF_8.name());

        servletResponse.setHeader("Cache-Control", "private");
        String metaData = this.samlService.metaData(
                this.identityProviderMetaData.getSingleSignOnServiceURI(),
                this.identityProviderMetaData.getName(),
                this.identityProviderMetaData.getDescription(),
                this.identityProviderMetaData.getLogoURI()
        );
        servletResponse.getWriter().write(metaData);
    }


}
