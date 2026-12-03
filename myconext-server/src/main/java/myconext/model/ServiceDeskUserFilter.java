package myconext.model;

import java.util.List;

/**
 * The filters of the service desk user overview. Empty or null filters are ignored. A user must match all filters
 * and all the values within a filter (logical AND)
 *
 * @param query        the name, email address, uid (global eduID) or eduID targeted to the institution, every word
 *                     must match
 * @param mfaMethods   {@link ServiceDeskUser#MFA_APP}, {@link ServiceDeskUser#MFA_PASSKEY} and / or
 *                     {@link ServiceDeskUser#MFA_PASSWORD}
 * @param affiliations the eduPersonAffiliations at the institution, or {@link ServiceDeskUser#AFFILIATION_NOT_LINKED}
 * @param roles        the names of the roles of the institution in Invite
 * @param blocked      null for all users, otherwise only the users with or without an active block for the institution
 */
public record ServiceDeskUserFilter(String query,
                                    List<String> mfaMethods,
                                    List<String> affiliations,
                                    List<String> roles,
                                    Boolean blocked) {
}
