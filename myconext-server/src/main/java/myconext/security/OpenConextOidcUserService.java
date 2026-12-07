package myconext.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import myconext.exceptions.MissingAttributesException;
import myconext.manage.Manage;
import myconext.model.ExternalUser;
import myconext.model.User;
import myconext.repository.ExternalUserRepository;
import myconext.repository.UserRepository;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static myconext.log.MDCContext.logWithContext;
import static myconext.security.CookieResolver.cookieByName;

public class OpenConextOidcUserService implements OAuth2UserService<OidcUserRequest, OidcUser> {

    private static final Log LOG = LogFactory.getLog(OpenConextOidcUserService.class);

    private final Environment environment;
    private final Manage manage;
    private final UserRepository userRepository;
    private final ExternalUserRepository externalUserRepository;
    private final OidcUserService delegate;
    private final String myConextEntityId;
    private final String myGuiHost;
    private final String serviceDeskHost;
    private final String activeHost;
    private final List<String> serviceDeskRoles;
    private final List<String> serviceDeskSecOpsRoles;

    public OpenConextOidcUserService(
            Environment environment,
            Manage manage,
            UserRepository userRepository,
            ExternalUserRepository externalUserRepository,
            String myConextEntityId,
            String myGuiHost,
            String serviceDeskHost,
            String activeHost,
            List<String> serviceDeskRoles,
            List<String> serviceDeskSecOpsRoles
    ) {
        this.environment = environment;
        this.manage = manage;
        this.userRepository = userRepository;
        this.externalUserRepository = externalUserRepository;
        this.delegate = new OidcUserService();
        this.myConextEntityId = myConextEntityId;
        this.myGuiHost = myGuiHost;
        this.serviceDeskHost = serviceDeskHost;
        this.activeHost = activeHost;
        this.serviceDeskRoles = serviceDeskRoles;
        this.serviceDeskSecOpsRoles = serviceDeskSecOpsRoles;
    }

    @Override
    public OidcUser loadUser(OidcUserRequest userRequest) throws OAuth2AuthenticationException {
        // Delegate to the default implementation for loading a user
        OidcUser oidcUser = delegate.loadUser(userRequest);
        Map<String, Object> claims = oidcUser.getUserInfo().getClaims();
        Map<String, Object> newClaims = new HashMap<>(claims);

        LOG.debug("Provision oidcUser: " + claims);

        String host;
        if (environment.acceptsProfiles(Profiles.of("test", "dev"))) {
            host = activeHost;
        } else {
            host = getHeader("host");
        }

        if (!StringUtils.hasText(host)) {
            throw new IllegalArgumentException("There is no host header in the request");
        }
        boolean logInToMyConext = host.toLowerCase().equals(this.myGuiHost);
        boolean logInToServiceDesk = host.toLowerCase().equals(this.serviceDeskHost);

        // Only the service desk has an error screen for missing attributes
        if (logInToServiceDesk) {
            assertRequiredClaims(claims);
        }

        String uid = ((List<String>) claims.get("uids")).getFirst();
        String schacHomeOrganization = claims.get("schac_home_organization").toString();
        String email = claims.get("email").toString();
        String givenName = claims.get("given_name").toString();
        String familyName = claims.get("family_name").toString();

        // Retrieve or provision the user (always ending up with a user to return)
        if (logInToMyConext) {
            Optional<User> optionalUser = userRepository.findUserByUid(uid);

            String preferredLanguage = cookieByName(getRequest(), "lang").map(Cookie::getValue).orElse("en");
            User user = optionalUser.orElseGet(() ->
                    provisionUser(uid, schacHomeOrganization, givenName, familyName, email, preferredLanguage));

            newClaims.put("id", user.getId());

            OidcUserInfo oidcUserInfo = new OidcUserInfo(newClaims);
            return new DefaultOidcUser(
                    mergeAuthorities(oidcUser.getAuthorities(), user.getAuthorities()),
                    oidcUser.getIdToken(),
                    oidcUserInfo);
        } else if (logInToServiceDesk) {
            Optional<ExternalUser> optionalExternalUser = externalUserRepository.findUserByUid(uid);

            List<String> memberships = Optional
                    .ofNullable(oidcUser.getClaimAsStringList("edumember_is_member_of"))
                    .orElse(Collections.emptyList());
            String surfCrmId = (String) claims.get("surf-crm-id");

            ExternalUser externalUser = optionalExternalUser.map(user -> syncServiceDeskUser(user, surfCrmId, memberships)).orElseGet(() ->
                    provisionServiceDeskUser(uid, schacHomeOrganization, givenName, familyName, email, surfCrmId, memberships));

            newClaims.put("id", externalUser.getId());

            OidcUserInfo oidcUserInfo = new OidcUserInfo(newClaims);
            return new DefaultOidcUser(
                    mergeAuthorities(oidcUser.getAuthorities(), externalUser.getAuthorities()),
                    oidcUser.getIdToken(),
                    oidcUserInfo);
        } else {
            throw new IllegalArgumentException("Unknown host header in the request: " + host);
        }
    }

    private static void assertRequiredClaims(Map<String, Object> claims) {
        List<String> missing = new ArrayList<>(Stream
                .of("schac_home_organization", "email", "given_name", "family_name", "surf-crm-id")
                .filter(name -> !(claims.get(name) instanceof String value && StringUtils.hasText(value)))
                .toList());
        if (!(claims.get("uids") instanceof List<?> uids && !uids.isEmpty())) {
            missing.add("uids");
        }
        if (!missing.isEmpty()) {
            throw new MissingAttributesException(
                    String.format("Missing attributes %s for user with sub: %s", missing, claims.get("sub")));
        }
    }

    private static Set<GrantedAuthority> mergeAuthorities(
            Collection<? extends GrantedAuthority> upstream,
            Collection<? extends GrantedAuthority> local) {
        Set<GrantedAuthority> merged = new LinkedHashSet<>(upstream);
        merged.addAll(local);
        return merged;
    }

    private String getHeader(String name) {
        HttpServletRequest request = getRequest();
        String header = request.getHeader(name);
        return StringUtils.hasText(header) ?
                new String(header.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8) : "";
    }


    public HttpServletRequest getRequest() {
        ServletRequestAttributes attrs = (ServletRequestAttributes)
                RequestContextHolder.currentRequestAttributes();
        return attrs.getRequest();
    }

    private User provisionUser(String uid, String schacHomeOrganization, String givenName, String familyName,
                               String email, String preferredLanguage) {
        User user = new User(uid, email, givenName, givenName, familyName, schacHomeOrganization,
                preferredLanguage, myConextEntityId, manage);
        user.setNewUser(false);
        user = userRepository.save(user);

        logWithContext(user, "add", "user", LOG, String.format("Provisioned new user %s", user.getEmail()));

        return user;
    }

    private ExternalUser provisionServiceDeskUser(String uid, String schacHomeOrganization, String givenName, String familyName,
                                                  String email, String surfCrmId, List<String> memberships) {
        ExternalUser user = new ExternalUser(uid, email, givenName, familyName, schacHomeOrganization, surfCrmId);
        applyMemberships(user, memberships);
        user.setNewUser(false);
        user = externalUserRepository.save(user);

        return user;
    }

    private ExternalUser syncServiceDeskUser(ExternalUser user, String surfCrmId, List<String> memberships) {
        boolean wasServiceDeskMember = user.isServiceDeskMember();
        boolean wasServiceDeskSecOps = user.isServiceDeskSecOps();
        applyMemberships(user, memberships);
        boolean surfCrmIdChanged = !surfCrmId.equals(user.getSurfCrmId());
        user.setSurfCrmId(surfCrmId);
        if (surfCrmIdChanged || user.isServiceDeskMember() != wasServiceDeskMember ||
                user.isServiceDeskSecOps() != wasServiceDeskSecOps) {
            externalUserRepository.save(user);
        }
        return user;
    }

    private void applyMemberships(ExternalUser user, List<String> memberships) {
        boolean isSecOps = this.serviceDeskSecOpsRoles.stream().anyMatch(memberships::contains);
        user.setServiceDeskSecOps(isSecOps);
        user.setServiceDeskMember(isSecOps || this.serviceDeskRoles.stream().anyMatch(memberships::contains));
    }
}
