package myconext.repository;

import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.Set;

/**
 * The users a service desk member can see and manage
 *
 * @param schacHomeOrganization the institution of the service desk member, users with a (external) linked account
 *                              for this institution are in scope
 * @param institutionGuid       the GUID of the institution in Manage, the key of the roles in Invite and of the
 *                              account blocks. Null if the institution is not known in Manage
 * @param roleUids              the uids of the users with a role of the institution in Invite, these are in scope as well
 */
public record ServiceDeskScope(String schacHomeOrganization,
                               String institutionGuid,
                               Collection<String> roleUids) {

    public ServiceDeskScope {
        roleUids = roleUids == null ? Set.of() : roleUids;
    }

    public boolean isValid() {
        return StringUtils.hasText(schacHomeOrganization);
    }

    public boolean canBlock() {
        return StringUtils.hasText(institutionGuid);
    }
}
