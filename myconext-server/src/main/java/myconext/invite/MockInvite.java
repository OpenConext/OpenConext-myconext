package myconext.invite;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.SneakyThrows;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Replacement of Invite when it is disabled. With the Spring profile `servicedesk` the roles are read at startup
 * from {@link #ROLES_LOCATION}, to try out the service desk locally. The users with these roles are seeded by
 * ServiceDeskControllerTest
 */
public class MockInvite implements Invite {

    private static final Log LOG = LogFactory.getLog(MockInvite.class);

    private static final String PROFILE = "servicedesk";

    //Roles by eduperson_principal_name, by organization GUID
    private static final String ROLES_LOCATION = "invite/servicedesk_roles.json";

    private final Map<String, Map<String, List<String>>> roles = new HashMap<>();

    public MockInvite(Environment environment) {
        if (environment.acceptsProfiles(Profiles.of(PROFILE))) {
            loadRoles();
        }
    }

    @Override
    public Map<String, List<String>> rolesByOrganizationGUID(String organizationGUID) {
        return roles.getOrDefault(organizationGUID, Map.of());
    }

    @SneakyThrows
    public void loadRoles() {
        InputStream inputStream = new ClassPathResource(ROLES_LOCATION).getInputStream();
        roles.putAll(new ObjectMapper().readValue(inputStream,
                new TypeReference<>() {
                }));
        LOG.info(String.format("Loaded the mock Invite roles of %s organizations from %s", roles.size(), ROLES_LOCATION));
    }

    public void setRoles(String organizationGUID, Map<String, List<String>> rolesByEppn) {
        roles.put(organizationGUID, rolesByEppn);
    }

    public void clear() {
        roles.clear();
    }

}
