package myconext.security;

import myconext.WireMockExtension;
import myconext.exceptions.MissingAttributesException;
import myconext.model.ExternalUser;
import myconext.repository.ExternalUserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class OpenConextOidcUserServiceTest {

    private static final String SERVICE_DESK_HOST = "servicedesk.myconext.nl";

    @RegisterExtension
    WireMockExtension mockServer = new WireMockExtension(8382);

    @Test
    void serviceDeskLoginWithMissingAttributes() {
        mockServer.stubFor(get(urlPathEqualTo("/userinfo")).willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody("{\"sub\":\"urn:john\",\"email\":\" \",\"uids\":[]}")));

        //The attributes are validated before any of the repositories is used
        OpenConextOidcUserService userService = userService(null);

        MissingAttributesException exception = assertThrows(MissingAttributesException.class,
                () -> userService.loadUser(userRequest()));
        assertEquals("Missing attributes [schac_home_organization, email, given_name, family_name, surf-crm-id, uids] " +
                "for user with sub: urn:john", exception.getMessage());
    }

    @Test
    void serviceDeskLoginUpdatesSurfCrmId() {
        mockServer.stubFor(get(urlPathEqualTo("/userinfo")).willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody("{\"sub\":\"urn:john\",\"uids\":[\"john\"],\"schac_home_organization\":\"example.com\"," +
                        "\"email\":\"john@example.com\",\"given_name\":\"John\",\"family_name\":\"Doe\"," +
                        "\"surf-crm-id\":\"new-crm-id\"}")));
        ExternalUser externalUser = new ExternalUser("john", "john@example.com", "John", "Doe", "example.com", null);
        ReflectionTestUtils.setField(externalUser, "id", "1");
        ExternalUserRepository externalUserRepository = mock(ExternalUserRepository.class);
        when(externalUserRepository.findUserByUid("john")).thenReturn(Optional.of(externalUser));

        userService(externalUserRepository).loadUser(userRequest());

        assertEquals("new-crm-id", externalUser.getSurfCrmId());
        verify(externalUserRepository).save(externalUser);

        //Nothing changed, so nothing to save
        userService(externalUserRepository).loadUser(userRequest());
        verify(externalUserRepository).save(externalUser);
    }

    private OpenConextOidcUserService userService(ExternalUserRepository externalUserRepository) {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("test");
        return new OpenConextOidcUserService(environment, null, null, externalUserRepository,
                "entity-id", "mijn.myconext.nl", SERVICE_DESK_HOST, SERVICE_DESK_HOST, List.of(), List.of());
    }

    private OidcUserRequest userRequest() {
        ClientRegistration clientRegistration = ClientRegistration.withRegistrationId("service_desk")
                .clientId("client")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("http://localhost/redirect")
                .authorizationUri("http://localhost:8382/authorize")
                .tokenUri("http://localhost:8382/token")
                .userInfoUri("http://localhost:8382/userinfo")
                .userNameAttributeName("sub")
                .scope("openid")
                .build();
        Instant now = Instant.now();
        OAuth2AccessToken accessToken = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, "token",
                now, now.plusSeconds(60), Set.of("openid"));
        OidcIdToken idToken = new OidcIdToken("id-token", now, now.plusSeconds(60), Map.of("sub", "urn:john"));
        return new OidcUserRequest(clientRegistration, accessToken, idToken);
    }
}
