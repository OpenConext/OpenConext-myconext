package myconext.repository;

import myconext.activity.ActivityContext;
import myconext.model.AccountBlock;
import myconext.model.Activity;
import myconext.model.ActivityEvent;
import myconext.model.EduID;
import myconext.model.ExternalLinkedAccount;
import myconext.model.IdpScoping;
import myconext.model.LinkedAccount;
import myconext.model.ServiceProvider;
import myconext.model.ServiceDeskUser;
import myconext.model.ServiceDeskStats;
import myconext.model.ProvisionedLinkedAccount;
import myconext.model.ServiceDeskUserDetail;
import myconext.model.ServiceDeskUserFilter;
import myconext.model.ServiceDeskUserSearchResult;
import myconext.model.User;
import myconext.tiqr.SURFSecureID;
import tiqr.org.model.Registration;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.query.Collation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Search for the users that have a linked account with the institution of a service desk member
 */
@Repository
public class ServiceDeskUserRepository {

    public static final int MAX_PAGE_SIZE = 100;

    //The collation of the user search, and of the institution indexes in MongoMapping used by the search
    public static final Collation CASE_INSENSITIVE = Collation.of(Locale.ENGLISH).strength(2);

    private static final List<String> SEARCH_FIELDS = List.of("email", "givenName", "familyName", "chosenName", "uid");

    private final MongoTemplate mongoTemplate;
    private final AccountBlockRepository accountBlockRepository;

    public enum BlockResult {
        DONE, USER_NOT_FOUND, CONFLICT
    }

    public ServiceDeskUserRepository(MongoTemplate mongoTemplate, AccountBlockRepository accountBlockRepository) {
        this.mongoTemplate = mongoTemplate;
        this.accountBlockRepository = accountBlockRepository;
    }

    /**
     * @param scope       only the users in scope of the service desk member are returned
     * @param rolesByEppn the names of the roles of the institution in Invite, by eduperson_principal_name
     * @param sortBy      name or email
     */
    public ServiceDeskUserSearchResult search(ServiceDeskScope scope,
                                              Map<String, List<String>> rolesByEppn,
                                              ServiceDeskUserFilter filter,
                                              String sortBy,
                                              boolean ascending,
                                              int page,
                                              int pageSize) {
        if (!scope.isValid()) {
            //Never return all users
            return new ServiceDeskUserSearchResult(List.of(), 0, page, pageSize);
        }
        int size = Math.max(1, Math.min(pageSize, MAX_PAGE_SIZE));
        int pageNumber = Math.max(0, page);

        //The number of blocked users of an institution is small, so they are fetched to filter and flag the users
        Set<String> blockedUserIds = accountBlockRepository.blockedUserIds(scope.institutionGuid());
        List<Criteria> criteria = new ArrayList<>();
        criteria.add(institutionCriteria(scope, blockedUserIds));
        criteria.addAll(searchCriteria(filter.query(), scope.institutionGuid()));
        if (!CollectionUtils.isEmpty(filter.mfaMethods())) {
            criteria.add(mfaCriteria(filter.mfaMethods()));
        }
        if (!CollectionUtils.isEmpty(filter.affiliations())) {
            criteria.add(affiliationCriteria(filter.affiliations(), scope.schacHomeOrganization()));
        }
        if (!CollectionUtils.isEmpty(filter.roles())) {
            criteria.add(roleCriteria(filter.roles(), rolesByEppn));
        }
        if (filter.blocked() != null) {
            criteria.add(filter.blocked() ? Criteria.where("_id").in(blockedUserIds) : Criteria.where("_id").nin(blockedUserIds));
        }
        Query query = new Query(new Criteria().andOperator(criteria))
                .collation(CASE_INSENSITIVE);

        long total = mongoTemplate.count(query, User.class);

        Sort.Direction direction = ascending ? Sort.Direction.ASC : Sort.Direction.DESC;
        Sort sort = "email".equals(sortBy) ?
                Sort.by(direction, "email") :
                Sort.by(direction, "familyName", "givenName").and(Sort.by("email"));
        List<User> users = mongoTemplate.find(query.with(PageRequest.of(pageNumber, size, sort)), User.class);

        List<ServiceDeskUser> result = users.stream()
                .map(user -> toServiceDeskUser(user, scope, blockedUserIds.contains(user.getId()))
                        .withRoles(roles(user, rolesByEppn)))
                .toList();
        return new ServiceDeskUserSearchResult(result, total, pageNumber, size);
    }

    /**
     * The schacHomeOrganization is always stored in lowercase, so an exact match can use the indexes created in
     * MongoMapping: the search uses {@link #CASE_INSENSITIVE} and the matching indexes, the stats the plain ones.
     * The users with a role of the institution in Invite are matched by their uid, which is indexed as well.
     */
    private Criteria institutionCriteria(ServiceDeskScope scope) {
        return institutionCriteria(scope.schacHomeOrganization(), scope.roleUids());
    }

    /**
     * The users with an active block of the institution stay in scope, also after they removed the linked account
     * or lost the role, otherwise the block could not be found nor lifted while it is still enforced at login
     */
    private Criteria institutionCriteria(ServiceDeskScope scope, Set<String> blockedUserIds) {
        Criteria institution = institutionCriteria(scope);
        if (CollectionUtils.isEmpty(blockedUserIds)) {
            return institution;
        }
        return new Criteria().orOperator(institution, Criteria.where("_id").in(blockedUserIds));
    }

    private Criteria institutionCriteria(String schacHomeOrganization, Collection<String> roleUids) {
        String organization = schacHomeOrganization.trim().toLowerCase(Locale.ROOT);
        List<Criteria> criteria = new ArrayList<>(List.of(
                Criteria.where("linkedAccounts.schacHomeOrganization").is(organization),
                Criteria.where("externalLinkedAccounts.schacHomeOrganization").is(organization)));
        if (!CollectionUtils.isEmpty(roleUids)) {
            criteria.add(Criteria.where("uid").in(roleUids));
        }
        return new Criteria().orOperator(criteria.toArray(Criteria[]::new));
    }

    private List<Criteria> searchCriteria(String queryString, String institutionGuid) {
        if (!StringUtils.hasText(queryString)) {
            return List.of();
        }
        return List.of(queryString.trim().split("\\s+")).stream()
                .map(word -> {
                    Pattern contains = Pattern.compile(Pattern.quote(word), Pattern.CASE_INSENSITIVE);
                    List<Criteria> fields = new ArrayList<>(SEARCH_FIELDS.stream()
                            .map(field -> Criteria.where(field).regex(contains))
                            .toList());
                    if (StringUtils.hasText(institutionGuid)) {
                        //Only the eduIDs of the institution, those of other institutions are not disclosed
                        fields.add(Criteria.where("eduIDS").elemMatch(new Criteria().andOperator(
                                Criteria.where("value").regex(contains),
                                new Criteria().orOperator(
                                        Criteria.where("serviceInstutionGuid").is(institutionGuid),
                                        Criteria.where("services.institutionGuid").is(institutionGuid)))));
                    }
                    return new Criteria().orOperator(fields.toArray(Criteria[]::new));
                })
                .toList();
    }

    /**
     * The user must have all the affiliations. They are matched on the linked accounts of the institution, with or
     * without scope (student@domain)
     */
    private Criteria affiliationCriteria(List<String> affiliations, String schacHomeOrganization) {
        String organization = schacHomeOrganization.trim().toLowerCase(Locale.ROOT);
        return new Criteria().andOperator(affiliations.stream()
                .map(affiliation -> ServiceDeskUser.AFFILIATION_NOT_LINKED.equals(affiliation) ?
                        notLinkedCriteria(organization) :
                        withAffiliation(affiliation, organization))
                .toArray(Criteria[]::new));
    }

    private Criteria withAffiliation(String affiliation, String organization) {
        //Staff and employee are one and the same affiliation for the service desk
        String names = "employee".equals(affiliation) ? "employee|staff" : Pattern.quote(affiliation);
        Pattern pattern = Pattern.compile("^(" + names + ")(@.*)?$", Pattern.CASE_INSENSITIVE);
        return new Criteria().orOperator(
                linkedAccountWith("linkedAccounts", organization, Criteria.where("eduPersonAffiliations").regex(pattern)),
                linkedAccountWith("externalLinkedAccounts", organization, Criteria.where("affiliations").regex(pattern)));
    }

    private Criteria notLinkedCriteria(String organization) {
        return new Criteria().norOperator(
                linkedAccountWith("linkedAccounts", organization, Criteria.where("eduPersonAffiliations.0").exists(true)),
                linkedAccountWith("externalLinkedAccounts", organization, Criteria.where("affiliations.0").exists(true)));
    }

    private Criteria linkedAccountWith(String field, String organization, Criteria criteria) {
        return Criteria.where(field).elemMatch(new Criteria().andOperator(
                Criteria.where("schacHomeOrganization").is(organization), criteria));
    }

    /**
     * The roles are stored in Invite, so the users are selected by the eduperson_principal_name (uid@schac_home) of
     * the users that have all the roles
     */
    private Criteria roleCriteria(List<String> roles, Map<String, List<String>> rolesByEppn) {
        Map<String, List<String>> uidsByOrganization = rolesByEppn.entrySet().stream()
                .filter(entry -> entry.getKey().lastIndexOf('@') > 0)
                .filter(entry -> entry.getValue().containsAll(roles))
                .map(Map.Entry::getKey)
                .collect(Collectors.groupingBy(eppn -> eppn.substring(eppn.lastIndexOf('@') + 1),
                        Collectors.mapping(eppn -> eppn.substring(0, eppn.lastIndexOf('@')), Collectors.toList())));
        if (uidsByOrganization.isEmpty()) {
            return Criteria.where("_id").exists(false);
        }
        return new Criteria().orOperator(uidsByOrganization.entrySet().stream()
                .map(entry -> new Criteria().andOperator(
                        Criteria.where("uid").in(entry.getValue()),
                        Criteria.where("schacHomeOrganization").is(entry.getKey())))
                .toArray(Criteria[]::new));
    }

    /**
     * The user must have all the MFA methods
     */
    private Criteria mfaCriteria(List<String> mfaMethods) {
        return new Criteria().andOperator(mfaMethods.stream()
                .map(this::mfaMethodCriteria)
                .toArray(Criteria[]::new));
    }

    private Criteria mfaMethodCriteria(String mfaMethod) {
        return switch (mfaMethod) {
            case ServiceDeskUser.MFA_APP -> new Criteria().orOperator(
                    Criteria.where("surfSecureId." + SURFSecureID.PHONE_VERIFIED).exists(true),
                    Criteria.where("surfSecureId." + SURFSecureID.RECOVERY_CODE).exists(true));
            case ServiceDeskUser.MFA_PASSKEY -> Criteria.where("publicKeyCredentials.0").exists(true);
            case ServiceDeskUser.MFA_PASSWORD -> Criteria.where("password").exists(true).ne(null).ne("");
            //Unknown methods match nothing
            default -> Criteria.where("_id").exists(false);
        };
    }

    /**
     * The number of eduID accounts in time for the institution. The aggregation only needs the created field, so it is
     * answered from the compound institution / created indexes in MongoMapping without reading any user document.
     * Therefore no collation is used: the schacHomeOrganization is always lowercase, and a collation forces MongoDB
     * to read the documents
     */
    public ServiceDeskStats stats(String schacHomeOrganization) {
        if (!StringUtils.hasText(schacHomeOrganization)) {
            return new ServiceDeskStats(null, 0, List.of());
        }
        Aggregation aggregation = Aggregation.newAggregation(
                Aggregation.match(institutionCriteria(schacHomeOrganization, List.of())),
                context -> createdPerMonth());
        List<Document> months = mongoTemplate.aggregate(aggregation, User.class, Document.class).getMappedResults();

        //Accounts without a creation date are counted in the baseline
        long baseline = 0;
        TreeMap<YearMonth, Long> perMonth = new TreeMap<>();
        for (Document month : months) {
            long count = ((Number) month.get("count")).longValue();
            String key = month.getString("_id");
            if (key == null) {
                baseline += count;
            } else {
                perMonth.merge(YearMonth.parse(key), count, Long::sum);
            }
        }

        String firstMonth = null;
        List<Long> added = new ArrayList<>();
        if (!perMonth.isEmpty()) {
            YearMonth first = perMonth.firstKey();
            YearMonth last = YearMonth.now(ZoneOffset.UTC);
            firstMonth = first.toString();
            for (YearMonth month = first; !month.isAfter(last); month = month.plusMonths(1)) {
                added.add(perMonth.getOrDefault(month, 0L));
            }
        }
        return new ServiceDeskStats(firstMonth, baseline, added);
    }

    /**
     * Groups the users by the UTC month ("yyyy-MM") of their creation, created is in epoch seconds. Users without a
     * creation date are grouped under null
     */
    private Document createdPerMonth() {
        Document createdDate = new Document("$toDate", new Document("$multiply", List.of("$created", 1000L)));
        Document month = new Document("$dateToString", new Document("format", "%Y-%m").append("date", createdDate));
        Document hasCreated = new Document("$gt", List.of(new Document("$ifNull", List.of("$created", 0L)), 0L));
        return new Document("$group", new Document("_id", new Document("$cond", Arrays.asList(hasCreated, month, null)))
                .append("count", new Document("$sum", 1)));
    }

    /**
     * @return the user, only if the user has a (external) linked account or a role for the institution (see the scope)
     */
    public Optional<ServiceDeskUserDetail> findDetail(String id, ServiceDeskScope scope) {
        if (!scope.isValid() || !StringUtils.hasText(id)) {
            return Optional.empty();
        }
        String schacHomeOrganization = scope.schacHomeOrganization();
        User user = mongoTemplate.findOne(userInScope(id, scope, true), User.class);
        if (user == null) {
            return Optional.empty();
        }
        List<AccountBlock> blocks = accountBlockRepository.history(user.getId(), scope.institutionGuid());
        List<String> verifiedBy = user.getExternalLinkedAccounts().stream()
                .map(ExternalLinkedAccount::getIdpScoping)
                .filter(Objects::nonNull)
                .map(IdpScoping::name)
                .distinct()
                .toList();
        boolean namesVerified = user.getExternalLinkedAccounts().stream()
                .anyMatch(ExternalLinkedAccount::areNamesValidated);
        return Optional.of(new ServiceDeskUserDetail(user.getId(), user.getUid(), user.getEduPersonPrincipalName(),
                user.getEmail(), user.getDerivedGivenName(), user.getDerivedFamilyName(), user.getChosenName(),
                user.getDerivedDateOfBirth(), namesVerified, blocks.stream().anyMatch(AccountBlock::isActive),
                blocks, mfaMethods(user), affiliations(user, schacHomeOrganization), verifiedBy, activities(user),
                institutionName(user, schacHomeOrganization, ProvisionedLinkedAccount::getGivenName),
                institutionName(user, schacHomeOrganization, ProvisionedLinkedAccount::getFamilyName)));
    }

    /**
     * The name as provided by the linked account of the user at the institution
     */
    private String institutionName(User user, String schacHomeOrganization,
                                   Function<ProvisionedLinkedAccount, String> name) {
        return Stream.concat(
                        user.getLinkedAccounts().stream()
                                .filter(account -> schacHomeOrganization.equalsIgnoreCase(account.getSchacHomeOrganization()))
                                .map(account -> (ProvisionedLinkedAccount) account),
                        user.getExternalLinkedAccounts().stream()
                                .filter(account -> schacHomeOrganization.equalsIgnoreCase(account.getSchacHomeOrganization()))
                                .map(account -> (ProvisionedLinkedAccount) account))
                .map(name)
                .filter(StringUtils::hasText)
                .findFirst()
                .orElse(null);
    }

    /**
     * Removes the eduID app of the user: the surfSecureId and the Tiqr registration, without the latter the user can
     * not set up the app again
     *
     * @param context the details of the activity that is recorded, e.g. the service desk member that reset the MFA
     * @return true if the user is found for the institution, false if the user was not found
     */
    public boolean resetMfa(String id, ServiceDeskScope scope, Map<String, String> context) {
        if (!scope.isValid() || !StringUtils.hasText(id)) {
            return false;
        }
        //Users only in scope because of a block are not managed by the institution any more
        Query query = userInScope(id, scope, false);
        Activity activity = new Activity(id, ActivityEvent.MFA_RESET, new Date(), context);
        Update update = new Update().unset("surfSecureId")
                .push("activities").slice(-User.MAX_ACTIVITIES).each(activity);
        if (mongoTemplate.updateFirst(query, update, User.class).getMatchedCount() == 0) {
            return false;
        }
        mongoTemplate.remove(new Query(Criteria.where("userId").is(id)), Registration.class);
        return true;
    }

    /**
     * @return the user, only if the institution manages the user: users only in scope because of a block are not
     */
    public Optional<User> findManagedUser(String id, ServiceDeskScope scope) {
        if (!scope.isValid() || !StringUtils.hasText(id)) {
            return Optional.empty();
        }
        return Optional.ofNullable(mongoTemplate.findOne(userInScope(id, scope, false), User.class));
    }

    /**
     * @param blockedInScope if a user with an active block of the institution is in scope, see
     *                       {@link #institutionCriteria(ServiceDeskScope, Set)}
     */
    private Query userInScope(String id, ServiceDeskScope scope, boolean blockedInScope) {
        if (blockedInScope && accountBlockRepository.isBlocked(id, scope.institutionGuid())) {
            return new Query(Criteria.where("_id").is(id));
        }
        return new Query(new Criteria().andOperator(Criteria.where("_id").is(id), institutionCriteria(scope)));
    }

    /**
     * Blocks the account of the user for all services of the institution, see {@link AccountBlock}
     *
     * @param context the details of the activity that is recorded, e.g. the service desk member that blocked the user
     * @return {@link BlockResult#CONFLICT} if the user is already blocked for the institution
     */
    public BlockResult block(String id, ServiceDeskScope scope, String reason, AccountBlock.Actor actor,
                             Map<String, String> context) {
        if (!scope.isValid() || !scope.canBlock() || !StringUtils.hasText(id) ||
                !mongoTemplate.exists(userInScope(id, scope, true), User.class)) {
            return BlockResult.USER_NOT_FOUND;
        }
        AccountBlock accountBlock = new AccountBlock(id, scope.institutionGuid(), scope.schacHomeOrganization(),
                reason, actor);
        if (!accountBlockRepository.block(accountBlock)) {
            return BlockResult.CONFLICT;
        }
        recordActivity(id, ActivityEvent.BLOCKED_ACCOUNT, context);
        return BlockResult.DONE;
    }

    /**
     * Deactivates the active block of the user for the institution, the block itself is kept
     *
     * @param context the details of the activity that is recorded, e.g. the service desk member that deblocked the user
     * @return {@link BlockResult#CONFLICT} if the user is not blocked for the institution
     */
    public BlockResult unblock(String id, ServiceDeskScope scope, String removalReason, AccountBlock.Actor actor,
                               Map<String, String> context) {
        if (!scope.isValid() || !scope.canBlock() || !StringUtils.hasText(id) ||
                !mongoTemplate.exists(userInScope(id, scope, true), User.class)) {
            return BlockResult.USER_NOT_FOUND;
        }
        if (!accountBlockRepository.unblock(id, scope.institutionGuid(), actor, removalReason)) {
            return BlockResult.CONFLICT;
        }
        recordActivity(id, ActivityEvent.DEBLOCKED_ACCOUNT, context);
        return BlockResult.DONE;
    }

    private void recordActivity(String id, ActivityEvent event, Map<String, String> context) {
        Activity activity = new Activity(id, event, new Date(), context);
        Update update = new Update().push("activities").slice(-User.MAX_ACTIVITIES).each(activity);
        mongoTemplate.updateFirst(new Query(Criteria.where("_id").is(id)), update, User.class);
    }

    /**
     * The recorded activities and the logins at services, as derived from the eduID's of the user. Most recent first
     */
    private List<Activity> activities(User user) {
        List<Activity> activities = new ArrayList<>(user.allActivities());
        for (EduID eduID : user.getEduIDS()) {
            for (ServiceProvider service : eduID.getServices()) {
                Map<String, String> context = new LinkedHashMap<>();
                context.put(ActivityContext.SERVICE, StringUtils.hasText(service.getName()) ? service.getName() : service.getEntityId());
                if (StringUtils.hasText(service.getNameNl())) {
                    context.put(ActivityContext.SERVICE_NL, service.getNameNl());
                }
                Date first = service.getCreatedAt() != null ? service.getCreatedAt() : eduID.getCreatedAt();
                if (first != null) {
                    activities.add(new Activity(user.getId(), ActivityEvent.SERVICE_FIRST_LOGIN, first, context));
                }
                if (service.getLastLogin() != null && !service.getLastLogin().equals(first)) {
                    activities.add(new Activity(user.getId(), ActivityEvent.SERVICE_LAST_LOGIN, service.getLastLogin(), context));
                }
            }
        }
        activities.sort(Comparator.comparing(Activity::getDateTime, Comparator.nullsFirst(Comparator.naturalOrder())).reversed());
        return activities;
    }

    private ServiceDeskUser toServiceDeskUser(User user, ServiceDeskScope scope, boolean blocked) {
        String name = String.join(" ",
                Stream.of(StringUtils.hasText(user.getChosenName()) ? user.getChosenName() : user.getGivenName(),
                                user.getFamilyName())
                        .filter(StringUtils::hasText)
                        .toList());
        return new ServiceDeskUser(user.getId(), user.getUid(), eduId(user, scope.institutionGuid()), name,
                user.getEmail(), blocked, mfaMethods(user), affiliations(user, scope.schacHomeOrganization()), List.of(),
                user.getEduPersonPrincipalName());
    }

    /**
     * @return the eduID targeted to the institution, or the uid of the user if there is none
     */
    private String eduId(User user, String institutionGuid) {
        if (!StringUtils.hasText(institutionGuid)) {
            return user.getUid();
        }
        return user.getEduIDS().stream()
                .filter(eduID -> institutionGuid.equals(eduID.getServiceInstutionGuid()) ||
                        eduID.getServices().stream().anyMatch(service -> institutionGuid.equals(service.getInstitutionGuid())))
                .map(EduID::getValue)
                .findFirst()
                .orElse(user.getUid());
    }

    private List<String> roles(User user, Map<String, List<String>> rolesByEppn) {
        return rolesByEppn.getOrDefault(user.getEduPersonPrincipalName(), List.of());
    }

    private List<String> mfaMethods(User user) {
        List<String> mfaMethods = new ArrayList<>();
        if (user.hasSecondFactor()) {
            mfaMethods.add(ServiceDeskUser.MFA_APP);
        }
        if (!CollectionUtils.isEmpty(user.getPublicKeyCredentials())) {
            mfaMethods.add(ServiceDeskUser.MFA_PASSKEY);
        }
        if (StringUtils.hasText(user.getPassword())) {
            mfaMethods.add(ServiceDeskUser.MFA_PASSWORD);
        }
        return mfaMethods;
    }

    private List<String> affiliations(User user, String schacHomeOrganization) {
        List<String> affiliations = new ArrayList<>();
        user.getLinkedAccounts().stream()
                .filter(account -> schacHomeOrganization.equalsIgnoreCase(account.getSchacHomeOrganization()))
                .map(LinkedAccount::getEduPersonAffiliations)
                .filter(Objects::nonNull)
                .flatMap(Collection::stream)
                .forEach(affiliations::add);
        user.getExternalLinkedAccounts().stream()
                .filter(account -> schacHomeOrganization.equalsIgnoreCase(account.getSchacHomeOrganization()))
                .map(ExternalLinkedAccount::getAffiliations)
                .filter(Objects::nonNull)
                .flatMap(Collection::stream)
                .forEach(affiliations::add);
        return affiliations.stream().distinct().toList();
    }

}
