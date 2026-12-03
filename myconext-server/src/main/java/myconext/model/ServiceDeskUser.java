package myconext.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/**
 * Summary of a {@link User} as shown in the service desk user overview
 *
 * @param eduId the eduID targeted to the institution of the service desk member, or the uid if there is none
 */
@JsonIgnoreProperties("eduPersonPrincipalName")
public record ServiceDeskUser(String id,
                              String uid,
                              String eduId,
                              String name,
                              String email,
                              boolean blocked,
                              List<String> mfaMethods,
                              List<String> affiliations,
                              List<String> roles,
                              String eduPersonPrincipalName) {

    public ServiceDeskUser withRoles(List<String> roles) {
        return new ServiceDeskUser(id, uid, eduId, name, email, blocked, mfaMethods, affiliations, roles, eduPersonPrincipalName);
    }

    public static final String MFA_APP = "app";
    public static final String MFA_PASSKEY = "passkey";
    public static final String MFA_PASSWORD = "password";

    //Filter value for the users without an affiliation at the institution
    public static final String AFFILIATION_NOT_LINKED = "none";

}
