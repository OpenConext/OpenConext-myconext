package myconext.security;

import jakarta.annotation.PreDestroy;
import lombok.SneakyThrows;
import myconext.config.CreateFromInstitutionProperties;
import myconext.crypto.KeyGenerator;
import myconext.exceptions.MissingAttributesException;
import myconext.geo.GeoLocation;
import myconext.mail.MailBox;
import myconext.manage.Manage;
import myconext.repository.AuthenticationRequestRepository;
import myconext.notifications.NotificationsService;
import myconext.repository.ExternalUserRepository;
import myconext.repository.UserLoginRepository;
import myconext.repository.UserRepository;
import org.apache.commons.io.IOUtils;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.core.io.Resource;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.security.web.authentication.preauth.AbstractPreAuthenticatedProcessingFilter;
import org.springframework.security.web.context.DelegatingSecurityContextRepository;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import saml.model.SAMLConfiguration;
import saml.model.SAMLIdentityProvider;
import saml.model.SAMLServiceProvider;

import java.io.IOException;
import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static java.util.stream.Collectors.toList;
import static org.springframework.security.config.Customizer.withDefaults;

@EnableWebSecurity
@EnableConfigurationProperties(CreateFromInstitutionProperties.class)
@EnableMethodSecurity
@Configuration
public class SecurityConfiguration {

    // Overview of the security configuration:
    // 1. SamlSecurity (@Order(1)) — Secures the SAML guest IdP endpoint (myconext guest login).
    // 2. InternalSecurityConfigurationAdapter (@Order default) — Secures the myconext and Service Desk portals via OAuth2/OIDC login against OpenConext.
    // 3. AppSecurity (@Order(2)) — Secures system-to-system OpenConext APIs with HTTP Basic auth.
    // 4. JWTSecurityConfig (@Order(3)) — Secures mobile app and myconext APIs via OAuth2 opaque token introspection.

    private static final Log LOG = LogFactory.getLog(SecurityConfiguration.class);

    @Bean
    public SecurityContextRepository securityContextRepository() {
        return new DelegatingSecurityContextRepository(
                new RequestAttributeSecurityContextRepository(),
                new HttpSessionSecurityContextRepository()
        );
    }

    @Configuration
    public static class MvcConfig implements WebMvcConfigurer {

        // Allow all origins and methods
        // Can also used to set allowed headers and credentials etc
        @Override
        public void addCorsMappings(CorsRegistry registry) {
            registry.addMapping("/**")
                    .allowedMethods("*")
                    .allowedOrigins("*");
        }
    }

    //1. SamlSecurity (@Order(1)) — Secures the SAML guest IdP endpoint (myconext guest login).
    @Configuration
    @Order(1)
    @EnableConfigurationProperties({IdentityProviderMetaData.class, FeatureProperties.class})
    public static class SamlSecurity {

        private final GuestIdpAuthenticationRequestFilter guestIdpAuthenticationRequestFilter;

        public SamlSecurity(@Value("${private_key_path}") Resource privateKeyPath,
                            @Value("${certificate_path}") Resource certificatePath,
                            @Value("${idp_entity_id}") String idpEntityId,
                            @Value("${sp_entity_id}") String spEntityId,
                            @Value("${account_metadata_url}") String accountMetadataUrl,
                            @Value("${login_gui_redirect_url}") String loginGuiRedirectUrl,
                            @Value("${remember_me_max_age_seconds}") int rememberMeMaxAge,
                            @Value("${tiqr_trust_for_pn_max_age_seconds}") int tiqrCookieMaxAge,
                            @Value("${nudge_eduid_app_login_days}") int nudgeAppDays,
                            @Value("${nudge_eduid_app_pause_days}") int nudgeAppDelayDays,
                            @Value("${remember_me_question_asked_days}") int rememberMeQuestionAskedDays,
                            @Value("${secure_cookie}") boolean secureCookie,
                            @Value("${email.magic-link-url}") String magicLinkUrl,
                            @Value("${account_linking_context_class_ref.linked_institution}") String linkedInstitution,
                            @Value("${account_linking_context_class_ref.validate_names}") String validateNames,
                            @Value("${account_linking_context_class_ref.validate_names_external}") String validateNamesExternal,
                            @Value("${account_linking_context_class_ref.affiliation_student}") String affiliationStudent,
                            @Value("${account_linking_context_class_ref.iap_medium}") String iapMedium,
                            @Value("${account_linking_context_class_ref.iap_high}") String iapHigh,
                            @Value("${account_linking_context_class_ref.profile_mfa}") String profileMfa,
                            @Value("${account_linking_context_class_ref.linked_institution_mfa}") String linkedInstitutionMfa,
                            @Value("${account_linking_context_class_ref.validate_names_mfa}") String validateNamesMfa,
                            @Value("${account_linking_context_class_ref.validate_names_external_mfa}") String validateNamesExternalMfa,
                            @Value("${account_linking_context_class_ref.affiliation_student_mfa}") String affiliationStudentMfa,
                            @Value("${account_linking_context_class_ref.iap_medium_mfa}") String iapMediumMfa,
                            @Value("${account_linking_context_class_ref.iap_high_mfa}") String iapHighMfa,
                            @Value("${linked_accounts.expiry-duration-days-non-validated}") long expiryNonValidatedDurationDays,
                            @Value("${sso_mfa_duration_seconds}") long ssoMFADurationSeconds,
                            @Value("${mobile_app_rp_entity_id}") String mobileAppROEntityId,
                            @Value("${feature.default_remember_me}") boolean featureDefaultRememberMe,
                            @Value("${feature.default_affiliate_email}") boolean featureDefaultAffiliateEmail,
                            @Value("${feature.use_app}") boolean featureUseApp,
                            @Value("${feature.use_global_uid}") boolean featureUseGlobalUid,
                            @Value("${default_affiliate_email_domain}") String defaultAffiliateEmailDomain,
                            @Value("${feature.requires_signed_authn_request}") boolean requiresSignedAuthnRequest,
                            FeatureProperties featureProperties,
                            AuthenticationRequestRepository authenticationRequestRepository,
                            UserRepository userRepository,
                            UserLoginRepository userLoginRepository,
                            GeoLocation geoLocation,
                            MailBox mailBox,
                            Manage serviceProviderResolver,
                            IdentityProviderMetaData identityProviderMetaData,
                            CookieValueEncoder cookieValueEncoder,
                            SecurityContextRepository securityContextRepository,
                            AccountBlockGuard accountBlockGuard,
                            NotificationsService notificationsService) {
            ACR.initialize(
                    linkedInstitution,
                    validateNames,
                    validateNamesExternal,
                    affiliationStudent,
                    iapMedium,
                    iapHigh,
                    profileMfa,
                    linkedInstitutionMfa,
                    validateNamesMfa,
                    validateNamesExternalMfa,
                    affiliationStudentMfa,
                    iapMediumMfa,
                    iapHighMfa
            );
            String[] keys = this.getKeys(certificatePath, privateKeyPath);
            final List<SAMLServiceProvider> serviceProviders = new ArrayList<>();

            List<String> spEntityIdentifiers = commaSeparatedToList(spEntityId);
            List<String> spMetaDataUrls = commaSeparatedToList(accountMetadataUrl);
            for (int i = 0; i < spEntityIdentifiers.size(); i++) {
                serviceProviders.add(new SAMLServiceProvider(spEntityIdentifiers.get(i), spMetaDataUrls.get(i)));
            }

            SAMLConfiguration configuration = new SAMLConfiguration(
                    new SAMLIdentityProvider(keys[0], keys[1], idpEntityId),
                    serviceProviders,
                    requiresSignedAuthnRequest
            );
            this.guestIdpAuthenticationRequestFilter = new GuestIdpAuthenticationRequestFilter(
                    loginGuiRedirectUrl,
                    serviceProviderResolver,
                    authenticationRequestRepository,
                    userRepository,
                    userLoginRepository,
                    geoLocation,
                    rememberMeMaxAge,
                    tiqrCookieMaxAge,
                    nudgeAppDays,
                    nudgeAppDelayDays,
                    rememberMeQuestionAskedDays,
                    secureCookie,
                    magicLinkUrl,
                    mailBox,
                    expiryNonValidatedDurationDays,
                    ssoMFADurationSeconds,
                    mobileAppROEntityId,
                    featureDefaultRememberMe,
                    featureDefaultAffiliateEmail,
                    featureUseApp,
                    featureUseGlobalUid,
                    featureProperties.getForceGlobalUidEntities(),
                    defaultAffiliateEmailDomain,
                    configuration,
                    identityProviderMetaData,
                    cookieValueEncoder,
                    securityContextRepository,
                    accountBlockGuard,
                    notificationsService
            );
        }

        @PreDestroy
        public void destroy() {
            this.guestIdpAuthenticationRequestFilter.shutdown();
        }

        @Bean
        public SecurityFilterChain samlSecurityFilterChain(HttpSecurity http, SecurityContextRepository securityContextRepository) throws Exception {
            http
                    .securityMatcher("/saml/guest-idp/**")
                    .csrf(csrf -> csrf.disable())
                    .sessionManagement(conf -> conf.sessionCreationPolicy(SessionCreationPolicy.ALWAYS))
                    .addFilterBefore(this.guestIdpAuthenticationRequestFilter,
                            AbstractPreAuthenticatedProcessingFilter.class)
                    .authorizeHttpRequests(auth -> auth
                            .anyRequest().hasRole("GUEST"))
                    //We need a reference to the securityContextRepository to update the authentication after an InstitutionAdmin invitation accept
                    .securityContext(securityContextConfigurer ->
                            securityContextConfigurer.securityContextRepository(securityContextRepository));

            return http.build();
        }

        private List<String> commaSeparatedToList(String spEntityId) {
            return Arrays.stream(spEntityId.split(",")).map(String::trim).collect(toList());
        }

        @SneakyThrows
        private String[] getKeys(Resource certificatePath, Resource privateKeyPath) {
            String privateKey;
            String certificate;
            if (privateKeyPath.exists() && certificatePath.exists()) {
                privateKey = read(privateKeyPath);
                certificate = read(certificatePath);
            } else {
                String[] keys = KeyGenerator.generateKeys();
                privateKey = keys[0];
                certificate = keys[1];
            }
            return new String[]{certificate, privateKey};
        }

        private String read(Resource resource) throws IOException {
            LOG.info("Reading resource: " + resource.getFilename());
            return IOUtils.toString(resource.getInputStream(), Charset.defaultCharset());
        }
    }

    //2. InternalSecurityConfigurationAdapter (@Order default) — Secures the myconext and Service Desk portals via OAuth2/OIDC login against OpenConext.
    @Order
    @Configuration
    public static class InternalSecurityConfigurationAdapter {

        private final AppAwareAuthorizationRequestResolver authorizationRequestResolver;

        public static final String ROLE_GUEST = "ROLE_GUEST";
        public static final String SERVICE_DESK = "SERVICE_DESK";
        public static final String SERVICE_DESK_SEC_OPS = "SERVICE_DESK_SEC_OPS";
        public static final String REGISTRATION_ID_MY_CONEXT = "my_conext";
        public static final String REGISTRATION_ID_SERVICE_DESK = "service_desk";

        private static final Set<String> ALLOWED_REGISTRATION_IDS =
                Set.of(REGISTRATION_ID_MY_CONEXT, REGISTRATION_ID_SERVICE_DESK);

        public InternalSecurityConfigurationAdapter(AppAwareAuthorizationRequestResolver authorizationRequestResolver) {
            this.authorizationRequestResolver = authorizationRequestResolver;
        }

        @Bean
        public SecurityFilterChain internalSecuritySecurityFilterChain(
                HttpSecurity http,
                Environment environment,
                Manage manage,
                UserRepository userRepository,
                ExternalUserRepository externalUserRepository,
                @Value("${myconext_entityid}") String mijnEduIDEntityId,
                @Value("${service_desk_roles}") String[] serviceDeskRoles,
                @Value("${service_desk_sec_ops_roles}") String[] serviceDeskSecOpsRoles,
                @Value("${service_desk_role_auto_provisioning}") boolean serviceDeskRoleAutoProvisioning,
                @Value("${host_headers.active}") String activeHost,
                @Value("${host_headers.my_gui}") String myGuiHost,
                @Value("${host_headers.service_desk}") String serviceDeskHost,
                @Value("${servicedesk_redirect_url}") String serviceDeskRedirectUrl) {
            http
                    .securityMatcher(
                            "/auth/**",
                            "/startSSO",
                            "/config",
                            "/tiqr/sp/**",
                            "/myconext/api/servicedesk/**",
                            "/login/oauth2/**",
                            "/oauth2/authorization/**",
                            "/myconext/api/sp/**")
                    .csrf(csrf -> csrf.disable())
                    .sessionManagement(smc -> smc.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                    .authorizeHttpRequests(authz -> authz
                            .requestMatchers("/myconext/api/servicedesk/logout")
                            .permitAll()
                            .requestMatchers(
                                    "/myconext/api/servicedesk/users/*/block",
                                    "/myconext/api/servicedesk/users/*/unblock",
                                    "/myconext/api/servicedesk/stats").hasAuthority(SERVICE_DESK_SEC_OPS)
                            .requestMatchers(
                                    "/myconext/api/servicedesk/**").hasAuthority(SERVICE_DESK)
                            .requestMatchers(
                                    "/config",
                                    "/myconext/api/idp/**",
                                    "/myconext/api/sp/create-from-institution",
                                    "/myconext/api/sp/create-from-institution/**",
                                    "/myconext/api/sp/idin/issuers",
                                    //The user confirms an email change by the service desk, possibly without access to the old email
                                    "/myconext/api/sp/service-desk/confirm-email",
                                    "/myconext/api/swagger-ui/**").permitAll()
                            .anyRequest().authenticated())
                    .oauth2Login(oAuth2LoginConfigurer -> oAuth2LoginConfigurer
                            // Resolver delegates to the default URL-based lookup
                            // (/oauth2/authorization/{registrationId}) and adds prompt=login when the
                            // original request had force= (OpenConext helper).
                            .authorizationEndpoint(authorization -> authorization
                                    .authorizationRequestResolver(this.authorizationRequestResolver)
                            )
                            .userInfoEndpoint(userInfoEndpointConfigurer -> userInfoEndpointConfigurer.oidcUserService(
                                    new OpenConextOidcUserService(
                                            environment, manage, userRepository, externalUserRepository, mijnEduIDEntityId, myGuiHost, serviceDeskHost, activeHost,
                                            Arrays.asList(serviceDeskRoles), Arrays.asList(serviceDeskSecOpsRoles)
                                    )
                            ))
                            .failureHandler(oauth2FailureHandler(serviceDeskRedirectUrl))
                    )
                    // With multiple ClientRegistrations Spring's default entry point would redirect
                    // unauthenticated users to a provider-chooser page (/login). Pick the right
                    // registrationId based on the `registration_id` query parameter on the
                    // (typically /auth/login) request.
                    .exceptionHandling(eh -> eh.authenticationEntryPoint(appAwareAuthenticationEntryPoint()));
            // Can be switched off (local_development_authentication=false) to test with the real authentication
            if (environment.acceptsProfiles(Profiles.of("local", "test"))
                    && environment.getProperty("local_development_authentication", Boolean.class, true)) {
                // Fake OIDC user so APIs work without hitting SURFconext.
                http.addFilterBefore(
                        new LocalDevelopmentAuthenticationFilter(userRepository, externalUserRepository, serviceDeskRoleAutoProvisioning),
                        AnonymousAuthenticationFilter.class);
            }
            return http.build();
        }

        private AuthenticationFailureHandler oauth2FailureHandler(String serviceDeskRedirectUrl) {
            // Spring's default for all other failures
            AuthenticationFailureHandler defaultFailureHandler = new SimpleUrlAuthenticationFailureHandler("/login?error");
            return (request, response, exception) -> {
                if (exception instanceof MissingAttributesException) {
                    LOG.warn(exception.getMessage());
                    response.sendRedirect(serviceDeskRedirectUrl + "/missing-attributes");
                } else {
                    defaultFailureHandler.onAuthenticationFailure(request, response, exception);
                }
            };
        }

        private AuthenticationEntryPoint appAwareAuthenticationEntryPoint() {
            return (request, response, authException) -> {
                String registrationId = request.getParameter("registration_id");
                if (!StringUtils.hasText(registrationId) || !ALLOWED_REGISTRATION_IDS.contains(registrationId)) {
                    registrationId = REGISTRATION_ID_MY_CONEXT;
                }
                response.sendRedirect(request.getContextPath() + "/oauth2/authorization/" + registrationId);
            };
        }
    }

    //3. AppSecurity (@Order(2)) — Secures system-to-system OpenConext APIs with HTTP Basic auth.
    @Configuration
    @Order(2)
    @EnableConfigurationProperties(ExternalApiConfiguration.class)
    public static class AppSecurity {

        private final ExternalApiConfiguration remoteUsers;

        public AppSecurity(ExternalApiConfiguration remoteUsers) {
            this.remoteUsers = remoteUsers;
        }

        @Bean
        public SecurityFilterChain appSecurityFilterChain(HttpSecurity http) throws Exception {
            String[] antPatterns = {
                    "/myconext/api/attribute-aggregation/**",
                    "/myconext/api/attribute-manipulation/**",
                    "/myconext/api/system/**",
                    "/myconext/api/invite/**",
                    "/api/remote-creation/**",
                    "/internal/prometheus"
            };
            http.securityMatcher(antPatterns)
                    .securityContext(sc -> sc.requireExplicitSave(false))
                    .csrf(csrf -> csrf.disable())
                    .authorizeHttpRequests(auth -> auth
                            .requestMatchers("/internal/prometheus").hasRole("actuator"))
                    .authorizeHttpRequests(auth -> auth
                            .requestMatchers(antPatterns).authenticated())
                    .httpBasic(withDefaults())
                    .authenticationProvider(inMemoryAuthenticationProvider())
                    .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
            return http.build();
        }

        private DaoAuthenticationProvider inMemoryAuthenticationProvider() {
            return new DaoAuthenticationProvider(new ExtendedInMemoryUserDetailsManager(remoteUsers.getRemoteUsers()));
        }

    }

    //4. JWTSecurityConfig (@Order(3)) — Secures mobile app and myconext APIs via OAuth2 opaque token introspection.
    @Configuration
    @Order(3)
    public static class JWTSecurityConfig {

        @Value("${eduid_api.oidcng_introspection_uri}")
        private String introspectionUri;

        @Value("${eduid_api.oidcng_client_id}")
        private String clientId;

        @Value("${eduid_api.oidcng_secret}")
        private String secret;

        @Bean
        public SecurityFilterChain jwtSecurityFilterChain(HttpSecurity http) throws Exception {
            String[] antPatterns = {"/myconext/api/eduid/**", "/mobile/**"};
            http.securityMatcher(antPatterns)
                    .csrf(AbstractHttpConfigurer::disable)
                    .authorizeHttpRequests(authz -> authz
                            .requestMatchers(
                                    "/mobile/api/idp/create",
                                    "/mobile/api/idp/v2/**",
                                    "/myconext/api/mobile/oidc/redirect",
                                    "/myconext/api/mobile/verify/redirect",
                                    "/mobile/api/create-from-mobile-api",
                                    "/mobile/api/create-from-mobile-api/in-app")
                            .permitAll()
                            .requestMatchers("/myconext/api/eduid/eppn").hasAuthority("SCOPE_eduid.nl/eppn")
                            .requestMatchers("/myconext/api/eduid/eduid").hasAuthority("SCOPE_eduid.nl/eduid")
                            .requestMatchers("/myconext/api/eduid/links").hasAuthority("SCOPE_eduid.nl/links")
                            .requestMatchers("/mobile/**").hasAuthority("SCOPE_eduid.nl/mobile")
                            .anyRequest().authenticated())
                    .oauth2ResourceServer(oauth2 -> oauth2.opaqueToken(token -> token
                            .introspectionUri(introspectionUri)
                            .introspectionClientCredentials(clientId, secret)));
            return http.build();
        }
    }
}
