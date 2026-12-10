package myconext.localidp;

import org.apache.commons.io.IOUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.core.io.Resource;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * Lets my-gui log in with the guest IdP of this application without SURFconext, see {@link LocalOidcProviderController}.
 * Start with: --spring.profiles.active=dev,local-idp
 */
@Configuration
@Profile(LocalIdpConfiguration.PROFILE)
public class LocalIdpConfiguration {

    public static final String PROFILE = "local-idp";
    public static final String BASE_PATH = "/local-oidc";

    /**
     * Without dev the OpenConextOidcUserService requires the host header of a real deployment, and dev activated
     * after local-idp points the oidcng provider back to SURFconext. Both fail at the first login, so fail at startup.
     */
    public LocalIdpConfiguration(Environment environment,
                                 @Value("${local_idp.base_url}") String baseUrl,
                                 @Value("${spring.security.oauth2.client.provider.oidcng.authorization-uri}") String authorizationUri) {
        if (!environment.acceptsProfiles(Profiles.of("dev")) || !authorizationUri.startsWith(baseUrl)) {
            throw new IllegalStateException(String.format(
                    "Profile %s requires the dev profile activated before it: --spring.profiles.active=dev,%s", PROFILE, PROFILE));
        }
    }

    @Bean
    public LocalSpSamlService localSpSamlService(@Value("${certificate_path}") Resource certificatePath,
                                                 @Value("${private_key_path}") Resource privateKeyPath,
                                                 @Value("${idp_entity_id}") String idpEntityId,
                                                 @Value("${local_idp.base_url}") String baseUrl) throws IOException {
        return new LocalSpSamlService(
                IOUtils.toString(certificatePath.getInputStream(), StandardCharsets.UTF_8),
                IOUtils.toString(privateKeyPath.getInputStream(), StandardCharsets.UTF_8),
                idpEntityId,
                baseUrl + "/metadata",
                baseUrl + "/acs");
    }

    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    public SecurityFilterChain localOidcProviderSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                .securityMatcher(BASE_PATH + "/**")
                // The SAML response is posted by the guest IdP and the token endpoint is called by the OAuth2 client
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(conf -> conf.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        return http.build();
    }
}
