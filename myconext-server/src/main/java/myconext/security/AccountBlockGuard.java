package myconext.security;

import myconext.manage.Manage;
import myconext.model.SamlAuthenticationRequest;
import myconext.model.ServiceProvider;
import myconext.model.User;
import myconext.repository.AccountBlockRepository;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Determines if an institution has blocked the account of a user for the service of a login request. A block applies
 * to all services of the institution, as coupled by the coin:institution_guid of the service in Manage.
 */
@Component
public class AccountBlockGuard {

    private final Manage manage;
    private final AccountBlockRepository accountBlockRepository;

    public AccountBlockGuard(Manage manage, AccountBlockRepository accountBlockRepository) {
        this.manage = manage;
        this.accountBlockRepository = accountBlockRepository;
    }

    /**
     * @return the GUID of an institution that blocked the user for one of the services in the chain of the request
     */
    public Optional<String> blockingInstitution(User user, SamlAuthenticationRequest samlAuthenticationRequest) {
        Set<String> institutionGuids = institutionGuids(entityIds(samlAuthenticationRequest));
        if (user == null || institutionGuids.isEmpty()) {
            return Optional.empty();
        }
        return accountBlockRepository.blockingInstitution(user.getId(), institutionGuids);
    }

    /**
     * All RequesterID's of the request and the issuer. Requests stored before the RequesterID's were stored only
     * have the (first) requesterEntityId
     */
    private static Set<String> entityIds(SamlAuthenticationRequest samlAuthenticationRequest) {
        Collection<String> requesterEntityIds = samlAuthenticationRequest.getRequesterEntityIds();
        return Stream.concat(
                        requesterEntityIds == null ? Stream.empty() : requesterEntityIds.stream(),
                        Stream.of(samlAuthenticationRequest.getRequesterEntityId(), samlAuthenticationRequest.getIssuer()))
                .filter(StringUtils::hasText)
                .collect(LinkedHashSet::new, Set::add, Set::addAll);
    }

    private Set<String> institutionGuids(Set<String> entityIds) {
        //Manage is cached in memory, only an unknown entityId is fetched from Manage
        return entityIds.stream()
                .map(manage::findServiceProviderByEntityId)
                .flatMap(Optional::stream)
                //Both, as the eduIDInstitutionGuid of a service may differ from its coin:institution_guid
                .flatMap(serviceProvider -> Stream.of(
                        serviceProvider.getInstitutionGuid(), serviceProvider.getCoinInstitutionGuid()))
                .filter(StringUtils::hasText)
                .collect(LinkedHashSet::new, Set::add, Set::addAll);
    }
}
