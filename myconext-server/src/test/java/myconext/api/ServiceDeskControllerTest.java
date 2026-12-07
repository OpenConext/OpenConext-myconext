package myconext.api;

import org.springframework.data.mongodb.core.query.Update;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import myconext.model.ChangeEmailHash;
import io.restassured.response.ValidatableResponse;
import myconext.AbstractIntegrationTest;
import myconext.activity.ActivityContext;
import myconext.invite.Invite;
import myconext.invite.MockInvite;
import myconext.model.Activity;
import myconext.model.ActivityEvent;
import myconext.model.EduID;
import myconext.model.ExternalUser;
import myconext.model.ServiceProvider;
import myconext.model.ControlCode;
import myconext.model.ExternalLinkedAccount;
import myconext.model.IdpScoping;
import myconext.model.ServiceDeskUser;
import myconext.model.ServiceDeskStats;
import myconext.model.AccountBlock;
import myconext.repository.AccountBlockRepository;
import myconext.repository.ServiceDeskUserRepository;
import com.mongodb.ExplainVerbosity;
import org.bson.Document;
import myconext.model.ServiceDeskUserDetail;
import myconext.model.ServiceDeskUserSearchResult;
import myconext.model.LinkedAccount;
import myconext.model.PublicKeyCredentials;
import myconext.model.User;
import myconext.tiqr.SURFSecureID;
import myconext.verify.AttributeMapper;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import tiqr.org.model.Registration;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "service_desk_role_auto_provisioning=True",
                "feature.service_desk_active=True",
                "host_headers.active=servicedesk.test2.eduid.nl"
        })
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class ServiceDeskControllerTest
        extends AbstractIntegrationTest {

    //The institution GUID of example.com, the institution of the service desk member, in MockManage
    private static final String INSTITUTION_GUID = "8017e83f-bca7-e911-90f2-0050569571ea";

    @Autowired
    private Invite invite;

    @Autowired
    private AccountBlockRepository accountBlockRepository;

    @Autowired
    private AttributeMapper attributeMapper;

    private MockInvite mockInvite() {
        return (MockInvite) invite;
    }

    @Test
    void getUserControlCode() {
        ControlCode controlCode = given()
                .when()
                .pathParam("code", "12345")
                .get("/myconext/api/servicedesk/user/{code}")
                .as(ControlCode.class);
        assertEquals("12345", controlCode.getCode());
        assertEquals("mdoe", controlCode.getUserUid());
    }

    @Test
    void rejectUserControlCode() {
        //Without a linked account or role the details of the user can not be viewed
        reject("12345", "mdoe", 200).body("userViewable", equalTo(false));

        User user = userRepository.findOneUserByEmail("mdoe@example.com");
        assertNull(user.getControlCode());
        assertTrue(user.getExternalLinkedAccounts().isEmpty());
        Activity activity = user.allActivities().getFirst();
        assertEquals(ActivityEvent.CONTROL_CODE_REJECTED, activity.getEvent());
        assertNotNull(activity.getContext().get(ActivityContext.NAME));
        assertNotNull(activity.getContext().get(ActivityContext.ACTOR));
        //The control code is no longer valid
        reject("12345", "mdoe", 404);
    }

    @Test
    void rejectUserControlCodeForbidden() {
        reject("12345", "bogus", 403);

        assertNotNull(userRepository.findOneUserByEmail("mdoe@example.com").getControlCode());
    }

    @Test
    void rejectUserControlCodeOfUserWithRole() {
        mockInvite().setRoles(INSTITUTION_GUID, Map.of("mdoe@eduid.nl", List.of("Guests")));
        try {
            reject("12345", "mdoe", 200).body("userViewable", equalTo(true));
        } finally {
            mockInvite().clear();
        }
    }

    private ValidatableResponse reject(String code, String userUid, int expectedStatus) {
        return given()
                .when()
                .body(Map.of("code", code, "userUid", userUid))
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .put("/myconext/api/servicedesk/reject")
                .then()
                .statusCode(expectedStatus);
    }

    @Test
    void getUserControlCodeNotFound() {
        given()
                .when()
                .pathParam("code", "Nope")
                .get("/myconext/api/servicedesk/user/{code}")
                .then()
                .statusCode(404);
    }

    @Test
    void validateDate() {
        Boolean valid = given()
                .when()
                .queryParam("dayOfBirth", "16 Mar 1981")
                .get("/myconext/api/servicedesk/validate")
                .as(Boolean.class);
        assertTrue(valid);
    }

    @Test
    void validateInvalidDate() {
        Boolean valid = given()
                .when()
                .queryParam("dayOfBirth", "Nope")
                .get("/myconext/api/servicedesk/validate")
                .as(Boolean.class);
        assertFalse(valid);
    }


    @Test
    void convertUserControlCode() {
        ControlCode controlCode = given()
                .when()
                .pathParam("code", "12345")
                .get("/myconext/api/servicedesk/user/{code}")
                .as(ControlCode.class);
        controlCode.setDayOfBirth("11 Mar 1987");
        controlCode.setDocumentId("QWERTY");

        given()
                .when()
                .body(controlCode)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .put("/myconext/api/servicedesk/approve")
                .then()
                .statusCode(201);

        User user = userRepository.findOneUserByEmail("mdoe@example.com");
        assertEquals(1, user.getExternalLinkedAccounts().size());
        assertNull(user.getControlCode());

        ExternalLinkedAccount externalLinkedAccount = user.getExternalLinkedAccounts().getFirst();
        assertEquals(controlCode.getDocumentId(), externalLinkedAccount.getDocumentId());
        //See myconext-server/src/test/resources/external_users.json
        assertEquals("example.com", externalLinkedAccount.getSchacHomeOrganization());

        DateTimeFormatter dateTimeFormatter = new DateTimeFormatterBuilder().appendPattern("dd-MM-yyyy").toFormatter();
        ZonedDateTime dateOfBirth = externalLinkedAccount.getDateOfBirth().toInstant().atZone(ZoneId.systemDefault());
        //See myconext-server/src/test/resources/users.json
        assertEquals("11-03-1987", dateTimeFormatter.format(dateOfBirth));
    }

    @Test
    void convertUserControlCodeForbidden() {
        ControlCode controlCode = new ControlCode("firstName", "lastName", "dayOfBirth");
        controlCode.setCode("12345");
        controlCode.setUserUid("bogus");

        given()
                .when()
                .body(controlCode)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .put("/myconext/api/servicedesk/approve")
                .then()
                .statusCode(403);
    }

    @Test
    void convertUserControlCodeLinkedAccountsPresent() {
        ControlCode controlCode = new ControlCode("firstName", "lastName", "dayOfBirth");
        controlCode.setCode("54321");

        User user = userRepository.findOneUserByEmail("jdoe@example.com");
        user.setControlCode(controlCode);
        userRepository.save(user);

        given()
                .when()
                .body(controlCode)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .put("/myconext/api/servicedesk/approve")
                .then()
                .statusCode(403);
    }

    @Test
    void logout() {
        given()
                .when()
                .get("/myconext/api/servicedesk/logout")
                .then()
                .statusCode(HttpStatus.OK.value());
    }

    @Test
    void searchUsers() {
        confirmIdentityOfMdoe();

        ServiceDeskUserSearchResult result = search(Map.of());
        assertEquals(1, result.total());
        assertEquals("mdoe@example.com", result.users().getFirst().email());
        assertEquals("mdoe", result.users().getFirst().uid());
        assertFalse(result.users().getFirst().blocked());
    }

    @Test
    void searchUsersWithRoles() {
        confirmIdentityOfMdoe();
        //The institution of the service desk member is example.com
        mockInvite().setRoles("8017e83f-bca7-e911-90f2-0050569571ea",
                Map.of("mdoe@surfguest.nl", List.of("Admins", "Readers"), "other@eduid.nl", List.of("Nope")));
        try {
            assertEquals(List.of("Admins", "Readers"), search(Map.of()).users().getFirst().roles());
        } finally {
            mockInvite().clear();
        }
        assertTrue(search(Map.of()).users().getFirst().roles().isEmpty());
    }

    @Test
    void searchUsersWithRoleOnly() {
        confirmIdentityOfMdoe();
        //jdoe has no linked account for example.com, but has a role of the institution in Invite
        mockInvite().setRoles("8017e83f-bca7-e911-90f2-0050569571ea",
                Map.of("1234567890@surfguest.nl", List.of("Guests"), "unknown@eduid.nl", List.of("Nope"),
                        "mdoe@other.org", List.of("Nope")));
        try {
            ServiceDeskUserSearchResult result = search(Map.of("sort", "email"));
            assertEquals(2, result.total());
            assertEquals(List.of("jdoe@example.com", "mdoe@example.com"),
                    result.users().stream().map(user -> user.email()).toList());
            assertEquals(List.of("Guests"), result.users().getFirst().roles());
            assertTrue(result.users().get(1).roles().isEmpty());
            //Paging includes the users with a role
            ServiceDeskUserSearchResult secondPage = search(Map.of("sort", "email", "size", "1", "page", "1"));
            assertEquals(2, secondPage.total());
            assertEquals("mdoe@example.com", secondPage.users().getFirst().email());
            //Filters apply to the users with a role
            assertEquals(1, search(Map.of("query", "jdoe")).total());

            String jdoeId = userRepository.findOneUserByEmail("jdoe@example.com").getId();
            given()
                    .when()
                    .pathParam("id", jdoeId)
                    .get("/myconext/api/servicedesk/users/{id}")
                    .then()
                    .statusCode(200);
        } finally {
            mockInvite().clear();
        }
        assertEquals(1, search(Map.of()).total());
    }

    @Test
    void searchUsesUidIndex() {
        //Same part of the filter and collation as the user search for users with a role in ServiceDeskUserRepository
        Document filter = new Document("uid", new Document("$in", List.of("1234567890", "mdoe")));
        Document explain = mongoTemplate.getCollection("users")
                .find(filter)
                .collation(ServiceDeskUserRepository.CASE_INSENSITIVE.toMongoCollation())
                .explain();
        String winningPlan = explain.get("queryPlanner", Document.class).get("winningPlan", Document.class).toJson();
        assertTrue(winningPlan.contains("IXSCAN"), winningPlan);
        assertFalse(winningPlan.contains("COLLSCAN"), winningPlan);
    }

    @Test
    void stats() {
        seedUsers();

        ServiceDeskStats stats = given()
                .when()
                .get("/myconext/api/servicedesk/stats")
                .as(ServiceDeskStats.class);
        //25 seeded users are linked to the institution of the service desk member, the other 5 are not
        assertNotNull(stats.firstMonth());
        assertEquals(25, stats.baseline() + stats.added().stream().mapToLong(Long::longValue).sum());
    }

    @Test
    void statsReadNoDocuments() {
        seedUsers();
        //Same match and group as ServiceDeskUserRepository#stats, without a collation
        List<Document> pipeline = List.of(
                new Document("$match", new Document("$or", List.of(
                        new Document("linkedAccounts.schacHomeOrganization", "example.com"),
                        new Document("externalLinkedAccounts.schacHomeOrganization", "example.com")))),
                new Document("$group", new Document("_id", new Document("$cond", Arrays.asList(
                        new Document("$gt", List.of(new Document("$ifNull", List.of("$created", 0L)), 0L)),
                        new Document("$dateToString", new Document("format", "%Y-%m").append("date",
                                new Document("$toDate", new Document("$multiply", List.of("$created", 1000L))))),
                        null)))
                        .append("count", new Document("$sum", 1))));
        Document explain = mongoTemplate.getCollection("users")
                .aggregate(pipeline)
                .explain(Document.class, ExplainVerbosity.EXECUTION_STATS);
        //Depending on the MongoDB version the stats are at the top or in the $cursor stage
        Document executionStats = explain.containsKey("executionStats") ?
                explain.get("executionStats", Document.class) :
                explain.getList("stages", Document.class).getFirst()
                        .get("$cursor", Document.class).get("executionStats", Document.class);
        assertTrue(executionStats.get("totalKeysExamined", Number.class).longValue() > 0, executionStats.toJson());
        assertEquals(0L, executionStats.get("totalDocsExamined", Number.class).longValue(), executionStats.toJson());
    }

    @Test
    void searchUsesInstitutionIndex() {
        //Same filter and collation as the user search in ServiceDeskUserRepository
        Document filter = new Document("$or", List.of(
                new Document("linkedAccounts.schacHomeOrganization", "example.com"),
                new Document("externalLinkedAccounts.schacHomeOrganization", "example.com")));
        Document explain = mongoTemplate.getCollection("users")
                .find(filter)
                .collation(ServiceDeskUserRepository.CASE_INSENSITIVE.toMongoCollation())
                .explain();
        String winningPlan = explain.get("queryPlanner", Document.class).get("winningPlan", Document.class).toJson();
        assertTrue(winningPlan.contains("IXSCAN"), winningPlan);
        assertFalse(winningPlan.contains("COLLSCAN"), winningPlan);
    }

    @Test
    void statsOtherInstitution() {
        ServiceDeskStats stats = given()
                .when()
                .get("/myconext/api/servicedesk/stats")
                .as(ServiceDeskStats.class);
        assertNull(stats.firstMonth());
        assertTrue(stats.added().isEmpty());
    }

    @Test
    void searchUsersOtherInstitution() {
        //The linked accounts of the test users are all for other institutions than the one of the service desk member
        assertEquals(0, search(Map.of()).total());
    }

    @Test
    void searchUsersQuery() {
        confirmIdentityOfMdoe();

        assertEquals(1, search(Map.of("query", "MDOE")).total());
        assertEquals(1, search(Map.of("query", "mary doe")).total());
        assertEquals(0, search(Map.of("query", "nope")).total());
    }

    @Test
    void searchUsersBlocked() {
        confirmIdentityOfMdoe();
        User user = userRepository.findOneUserByEmail("mdoe@example.com");
        //A block of another institution does not count
        insertBlock(user.getId(), "other-institution-guid");
        assertEquals(0, search(Map.of("blocked", "true")).total());
        assertFalse(search(Map.of()).users().getFirst().blocked());

        insertBlock(user.getId(), INSTITUTION_GUID);
        assertEquals(1, search(Map.of("blocked", "true")).total());
        assertEquals(0, search(Map.of("blocked", "false")).total());
        assertTrue(search(Map.of()).users().getFirst().blocked());
    }

    @Test
    void searchUsersMfa() {
        confirmIdentityOfMdoe();
        User user = userRepository.findOneUserByEmail("mdoe@example.com");

        assertEquals(0, search(Map.of("mfa", "app")).total());
        assertEquals(0, search(Map.of("mfa", "passkey")).total());

        user.getSurfSecureId().put(SURFSecureID.PHONE_VERIFIED, "+31612345678");
        userRepository.save(user);

        ServiceDeskUserSearchResult result = search(Map.of("mfa", "app"));
        assertEquals(1, result.total());
        assertEquals(java.util.List.of("app", "password"), result.users().getFirst().mfaMethods());
        assertEquals(1, search(Map.of("mfa", "password,app")).total());
        assertEquals(0, search(Map.of("mfa", "passkey,app")).total());
        assertEquals(0, search(Map.of("mfa", "passkey")).total());
    }

    @Test
    void searchUsersPagination() {
        confirmIdentityOfMdoe();

        ServiceDeskUserSearchResult result = search(Map.of("page", "1", "size", "1"));
        assertEquals(1, result.total());
        assertEquals(1, result.page());
        assertEquals(0, result.users().size());
    }

    @Test
    void searchUsersSeedPagingAndSorting() {
        confirmIdentityOfMdoe();
        seedUsers();

        //25 seeded users + mdoe, all linked to example.com. The 5 users of other.org must never be returned
        ServiceDeskUserSearchResult first = search(Map.of("size", "10"));
        assertEquals(26, first.total());
        assertEquals(10, first.users().size());
        assertEquals(0, first.page());

        assertEquals(10, search(Map.of("size", "10", "page", "1")).users().size());
        ServiceDeskUserSearchResult last = search(Map.of("size", "10", "page", "2"));
        assertEquals(6, last.users().size());
        assertEquals(0, search(Map.of("size", "10", "page", "3")).users().size());

        //All pages together contain every user exactly once
        List<String> ids = new ArrayList<>();
        for (int page = 0; page < 3; page++) {
            search(Map.of("size", "10", "page", String.valueOf(page))).users().forEach(u -> ids.add(u.id()));
        }
        assertEquals(26, ids.stream().distinct().count());

        //Sorting by name (default) ascending and descending
        List<String> asc = search(Map.of("size", "100", "sort", "name", "direction", "asc")).users()
                .stream().map(u -> u.name()).toList();
        List<String> desc = search(Map.of("size", "100", "sort", "name", "direction", "desc")).users()
                .stream().map(u -> u.name()).toList();
        assertEquals(asc.reversed(), desc);

        //Sorting by email
        List<String> emails = search(Map.of("size", "100", "sort", "email", "direction", "asc")).users()
                .stream().map(u -> u.email()).toList();
        assertEquals(emails.stream().sorted(String.CASE_INSENSITIVE_ORDER).toList(), emails);

        //Filters
        assertEquals(5, search(Map.of("size", "100", "blocked", "true")).total());
        assertEquals(21, search(Map.of("size", "100", "blocked", "false")).total());
        assertEquals(9, search(Map.of("size", "100", "mfa", "passkey")).total());
        assertEquals(9, search(Map.of("size", "100", "mfa", "app")).total());
        //mdoe has a password too
        assertEquals(8, search(Map.of("size", "100", "mfa", "password")).total());
        //Methods are combined with AND: only seed0 and seed12 have all three
        assertEquals(3, search(Map.of("size", "100", "mfa", "app,passkey")).total());
        assertEquals(2, search(Map.of("size", "100", "mfa", "password,app,passkey")).total());
        assertEquals(0, search(Map.of("size", "100", "mfa", "app,unknown")).total());
        assertEquals(26, search(Map.of("size", "100", "query", "example.com")).total());
        assertEquals(3, search(Map.of("size", "100", "query", "Jansen")).total());
    }

    /**
     * Runs last (see {@link Order}), so the seeded users stay in the database after the test run. Start the server with
     * the profiles `dev,servicedesk` (or `test,servicedesk` to skip the IdP) to see them in the user tab of the
     * servicedesk-gui, MockInvite then reads the same roles as used here.
     */
    @Test
    @Order(Integer.MAX_VALUE)
    void searchUsersSeedUserTab() {
        confirmIdentityOfMdoe();
        mockInvite().loadRoles();
        try {
            seedUserTab();

            ServiceDeskUserSearchResult result = search(Map.of("size", "100"));
            //25 seeded users + mdoe + 14 extra users linked to example.com, and 6 users that only have a role
            assertEquals(46, result.total());
            Map<String, ServiceDeskUser> users = result.users().stream()
                    .collect(Collectors.toMap(ServiceDeskUser::uid, Function.identity()));
            //Every role of the institution in the JSON of MockInvite belongs to a seeded user
            mockInvite().rolesByOrganizationGUID(INSTITUTION_GUID).forEach((eppn, roles) -> {
                String uid = eppn.substring(0, eppn.indexOf('@'));
                assertTrue(users.containsKey(uid), eppn);
                assertEquals(roles, users.get(uid).roles(), eppn);
            });
            //Neither a linked account, nor a role of the institution
            assertFalse(users.containsKey("sd-no-role"));
            assertFalse(users.containsKey("sd-other-institution-role"));
            assertTrue(users.get("seed4").roles().isEmpty());

            assertTrue(users.get("sd-reblocked").blocked());
            assertTrue(users.get("sd-guest-blocked").blocked());
            assertFalse(users.get("sd-unblocked").blocked());
            assertFalse(users.get("sd-blocked-elsewhere").blocked());
            assertEquals(List.of("app", "passkey", "password"), users.get("sd-all-mfa").mfaMethods());
            assertEquals(List.of("app"), users.get("sd-recovery-code").mfaMethods());
        } finally {
            mockInvite().clear();
        }
    }

    @Test
    void searchUsersEduId() {
        confirmIdentityOfMdoe();
        User user = userRepository.findOneUserByEmail("mdoe@example.com");
        //Without an eduID targeted to the institution the uid is shown
        assertEquals("mdoe", search(Map.of()).users().getFirst().eduId());

        user.getEduIDS().add(new EduID("targeted-value", institutionServiceProvider(INSTITUTION_GUID)));
        user.getEduIDS().add(new EduID("foreign-value", institutionServiceProvider("other-institution-guid")));
        userRepository.save(user);

        assertEquals("targeted-value", search(Map.of()).users().getFirst().eduId());
        assertEquals(1, search(Map.of("query", "TARGETED-val")).total());
        assertEquals(1, search(Map.of("query", "mdoe targeted")).total());
        //The eduIDs of other institutions can not be searched
        assertEquals(0, search(Map.of("query", "foreign-value")).total());
    }

    @Test
    void searchUsersAffiliationAndRoleFilter() {
        mockInvite().setRoles(INSTITUTION_GUID, Map.of(
                "seed0@eduid.nl", List.of("Admins", "Readers, and writers"),
                "seed1@eduid.nl", List.of("Readers, and writers"),
                "seed25@eduid.nl", List.of("Guests")));
        try {
            seedUsers();
            //seed25 is only linked to another institution, so is not linked here
            assertEquals(26, search(Map.of("size", "100")).total());
            assertEquals(List.of("seed25"), uids(Map.of("affiliation", "none", "query", "seed25")));
            long student = search(Map.of("affiliation", "student")).total();
            long employee = search(Map.of("affiliation", "employee")).total();
            assertTrue(student > 0 && employee > 0);
            //Multiple affiliations are combined with AND
            ServiceDeskUserSearchResult studentMembers = search(Map.of("affiliation", "student,member", "size", "100"));
            assertTrue(studentMembers.total() > 0 && studentMembers.total() < student);
            studentMembers.users().forEach(user ->
                    assertTrue(user.affiliations().containsAll(List.of("student", "member"))));
            assertEquals(0, search(Map.of("affiliation", "student,none")).total());
            search(Map.of("affiliation", "employee", "size", "100")).users().forEach(user ->
                    assertTrue(user.affiliations().contains("employee") || user.affiliations().contains("staff")));
            search(Map.of("affiliation", "none", "size", "100")).users()
                    .forEach(user -> assertTrue(user.affiliations().isEmpty()));

            assertEquals(List.of("Admins", "Guests", "Readers, and writers"), List.of(given()
                    .when()
                    .get("/myconext/api/servicedesk/roles")
                    .as(String[].class)));
            assertEquals(2, search(Map.of("role", "Readers, and writers")).total());
            assertEquals(List.of("seed25"), uids(Map.of("role", "Guests")));
            assertEquals(0, search(Map.of("role", "Unknown")).total());
            //Multiple roles are combined with AND
            assertEquals(List.of("seed0"), uids("role", "Admins", "Readers, and writers"));
            assertEquals(List.of(), uids("role", "Admins", "Guests"));
        } finally {
            mockInvite().clear();
        }
    }

    private List<String> uids(String queryParam, Object... values) {
        return given()
                .when()
                .queryParam(queryParam, List.of(values))
                .get("/myconext/api/servicedesk/users")
                .as(ServiceDeskUserSearchResult.class)
                .users().stream().map(ServiceDeskUser::uid).toList();
    }

    private List<String> uids(Map<String, String> queryParams) {
        return search(queryParams).users().stream().map(ServiceDeskUser::uid).toList();
    }

    private ServiceProvider institutionServiceProvider(String institutionGuid) {
        ServiceProvider serviceProvider = serviceProvider("https://" + institutionGuid, "Institution service");
        serviceProvider.setInstitutionGuid(institutionGuid);
        return serviceProvider;
    }

    @Test
    void userDetail() {
        confirmIdentityOfMdoe();
        String id = search(Map.of()).users().getFirst().id();

        ServiceDeskUserDetail detail = given()
                .when()
                .pathParam("id", id)
                .get("/myconext/api/servicedesk/users/{id}")
                .as(ServiceDeskUserDetail.class);
        assertEquals(id, detail.id());
        assertEquals("mdoe", detail.uid());
        assertEquals("mdoe@example.com", detail.email());
        assertEquals("mdoe@" + userRepository.findOneUserByEmail("mdoe@example.com").getSchacHomeOrganization(),
                detail.eduPersonPrincipalName());
        assertNotNull(detail.dateOfBirth());
        assertTrue(detail.verifiedBy().contains("serviceDesk"));
        assertTrue(detail.mfaMethods().contains("password"));
        assertNotNull(detail.activities());
    }

    @Test
    void userDetailServiceLogins() {
        confirmIdentityOfMdoe();
        User user = userRepository.findOneUserByEmail("mdoe@example.com");
        user.getEduIDS().add(new EduID(UUID.randomUUID().toString(), serviceProvider("https://mock-sp", "Mock SP")));
        userRepository.save(user);

        ServiceDeskUserDetail detail = given()
                .when()
                .pathParam("id", user.getId())
                .get("/myconext/api/servicedesk/users/{id}")
                .as(ServiceDeskUserDetail.class);
        Activity login = detail.activities().stream()
                .filter(activity -> activity.getEvent() == ActivityEvent.SERVICE_FIRST_LOGIN)
                .findFirst()
                .orElseThrow();
        assertEquals("Mock SP", login.getContext().get("service"));
        assertEquals(1, detail.activities().stream()
                .filter(activity -> activity.getEvent() == ActivityEvent.SERVICE_LAST_LOGIN).count());
        //Most recent first
        for (int i = 1; i < detail.activities().size(); i++) {
            assertFalse(detail.activities().get(i).getDateTime().after(detail.activities().get(i - 1).getDateTime()));
        }
    }

    private ServiceProvider serviceProvider(String entityId, String name) {
        return serviceProvider(entityId, name, null);
    }

    private ServiceProvider serviceProvider(String entityId, String name, String nameNl) {
        ServiceProvider serviceProvider = new ServiceProvider();
        serviceProvider.setEntityId(entityId);
        serviceProvider.setName(name);
        serviceProvider.setNameNl(nameNl);
        serviceProvider.setLogoUrl("https://static.surfconext.nl/media/sp/eduid.png");
        serviceProvider.setHomeUrl("https://eduid.nl/");
        serviceProvider.setInstitutionGuid("ad93daef-0911-e511-80d0-005056956c1a");
        serviceProvider.setCreatedAt(new Date(System.currentTimeMillis() - 5 * 24 * 3600 * 1000L));
        serviceProvider.setLastLogin(new Date());
        return serviceProvider;
    }

    @Test
    void blockUser() {
        confirmIdentityOfMdoe();
        String id = search(Map.of()).users().getFirst().id();
        assertFalse(search(Map.of()).users().getFirst().blocked());

        block(id, "Hacking attempt", 200);

        User blocked = userRepository.findOneUserByEmail("mdoe@example.com");
        assertTrue(accountBlockRepository.isBlocked(id, INSTITUTION_GUID));
        assertFalse(accountBlockRepository.isBlocked(id, "other-institution-guid"));
        assertEquals(1, search(Map.of("blocked", "true")).total());
        AccountBlock block = accountBlockRepository.history(id, INSTITUTION_GUID).getFirst();
        assertEquals("Hacking attempt", block.getReason());
        assertEquals("example.com", block.getSchacHomeOrganization());
        assertEquals("Mary Doe", block.getCreatedBy().name());
        assertNotNull(block.getCreatedBy().eduPersonPrincipalName());
        assertNotNull(block.getCreatedAt());
        assertNull(block.getRemovedAt());
        Activity activity = blocked.recentActivities(1).getFirst();
        assertEquals(ActivityEvent.BLOCKED_ACCOUNT, activity.getEvent());
        assertNotNull(activity.getContext().get("actor"));
        assertEquals("Mary Doe", activity.getContext().get("name"));
    }

    @Test
    void unblockUser() {
        confirmIdentityOfMdoe();
        String id = search(Map.of()).users().getFirst().id();
        block(id, "First", 200);
        unblock(id, "Resolved", 200);

        User unblocked = userRepository.findOneUserByEmail("mdoe@example.com");
        assertFalse(accountBlockRepository.isBlocked(id, INSTITUTION_GUID));
        assertEquals(0, search(Map.of("blocked", "true")).total());
        assertEquals(ActivityEvent.DEBLOCKED_ACCOUNT, unblocked.recentActivities(1).getFirst().getEvent());
        assertEquals(ActivityEvent.BLOCKED_ACCOUNT, unblocked.recentActivities(2).get(1).getEvent());

        //A user can be blocked again, the history of all blocks is kept and shown in the details
        block(id, "Second", 200);
        ServiceDeskUserDetail detail = given()
                .when()
                .pathParam("id", id)
                .get("/myconext/api/servicedesk/users/{id}")
                .as(ServiceDeskUserDetail.class);
        assertTrue(detail.blocked());
        assertEquals(List.of("Second", "First"), detail.blocks().stream().map(AccountBlock::getReason).toList());
        AccountBlock removed = detail.blocks().get(1);
        assertNotNull(removed.getRemovedAt());
        assertEquals("Resolved", removed.getRemovalReason());
        assertEquals("Mary Doe", removed.getRemovedBy().name());
    }

    @Test
    void blockUserTwice() {
        confirmIdentityOfMdoe();
        String id = search(Map.of()).users().getFirst().id();
        block(id, "First", 200);
        //At most one active block per institution
        block(id, "Second", 409);
        assertEquals(1, accountBlockRepository.history(id, INSTITUTION_GUID).size());
    }

    @Test
    void blockUserWithoutReason() {
        confirmIdentityOfMdoe();
        String id = search(Map.of()).users().getFirst().id();
        block(id, "  ", 400);
        block(id, "x".repeat(AccountBlock.MAX_REASON_LENGTH + 1), 400);
        assertFalse(accountBlockRepository.isBlocked(id, INSTITUTION_GUID));
    }

    @Test
    void unblockUserNotBlocked() {
        confirmIdentityOfMdoe();
        String id = search(Map.of()).users().getFirst().id();
        //The reason of an unblock is optional
        given()
                .when()
                .pathParam("id", id)
                .put("/myconext/api/servicedesk/users/{id}/unblock")
                .then()
                .statusCode(409);
    }

    @Test
    void orphanedBlockCanBeLifted() {
        confirmIdentityOfMdoe();
        String id = search(Map.of()).users().getFirst().id();
        block(id, "Hacking attempt", 200);
        //The user removes the linked account of the institution, the block is still enforced at login
        User user = userRepository.findOneUserByEmail("mdoe@example.com");
        user.getLinkedAccounts().clear();
        user.getExternalLinkedAccounts().clear();
        userRepository.save(user);
        assertTrue(accountBlockRepository.isBlocked(id, INSTITUTION_GUID));

        //So the user is still in scope of the institution that blocked the user
        ServiceDeskUserSearchResult blocked = search(Map.of("blocked", "true"));
        assertEquals(1, blocked.total());
        assertEquals(id, blocked.users().getFirst().id());
        assertTrue(blocked.users().getFirst().blocked());
        assertEquals(1, search(Map.of("query", "mdoe")).total());
        assertTrue(detail(id, 200).blocked());
        //Blocking again is a conflict, not an unknown user
        block(id, "Again", 409);
        //The institution does not manage the MFA of a user that is not affiliated any more
        given()
                .when()
                .pathParam("id", id)
                .body(Map.of("documentId", "A1B2C3"))
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .put("/myconext/api/servicedesk/users/{id}/reset-mfa")
                .then()
                .statusCode(404);

        unblock(id, "Left the institution", 200);
        assertFalse(accountBlockRepository.isBlocked(id, INSTITUTION_GUID));
        //Once the block is lifted, the user is out of scope again
        assertEquals(0, search(Map.of()).total());
        detail(id, 404);
        unblock(id, "Again", 404);
    }

    @Test
    void orphanedBlockOfOtherInstitution() {
        //The user has no linked account nor role of the institution of the service desk member
        String id = userRepository.findOneUserByEmail("mdoe@example.com").getId();
        detail(id, 404);

        insertBlock(id, "other-institution-guid");
        detail(id, 404);
        assertEquals(0, search(Map.of("blocked", "true")).total());
        unblock(id, "Not ours", 404);
        assertTrue(accountBlockRepository.isBlocked(id, "other-institution-guid"));

        //A block of the institution itself brings the user in scope
        insertBlock(id, INSTITUTION_GUID);
        assertTrue(detail(id, 200).blocked());
        assertEquals(1, search(Map.of("blocked", "true")).total());
    }

    private ServiceDeskUserDetail detail(String id, int expectedStatus) {
        io.restassured.response.Response response = given()
                .when()
                .pathParam("id", id)
                .get("/myconext/api/servicedesk/users/{id}");
        response.then().statusCode(expectedStatus);
        return expectedStatus == 200 ? response.as(ServiceDeskUserDetail.class) : null;
    }

    @Test
    void blocksRemovedWithUser() {
        confirmIdentityOfMdoe();
        User user = userRepository.findOneUserByEmail("mdoe@example.com");
        block(user.getId(), "Reason", 200);
        insertBlock(user.getId(), "other-institution-guid");
        String otherId = userRepository.findOneUserByEmail("jdoe@example.com").getId();
        insertBlock(otherId, INSTITUTION_GUID);

        userRepository.delete(user);

        assertTrue(accountBlockRepository.history(user.getId(), INSTITUTION_GUID).isEmpty());
        assertTrue(accountBlockRepository.history(user.getId(), "other-institution-guid").isEmpty());
        assertTrue(accountBlockRepository.isBlocked(otherId, INSTITUTION_GUID));
    }

    @Test
    void searchUsesAccountBlockIndex() {
        Document filter = new Document("institutionGuid", INSTITUTION_GUID).append("removedAt", null);
        Document explain = mongoTemplate.getCollection("account_blocks").find(filter).explain();
        String winningPlan = explain.get("queryPlanner", Document.class).get("winningPlan", Document.class).toJson();
        assertTrue(winningPlan.contains("account_block_active_unique"), winningPlan);
    }

    @Test
    void resetMfa() {
        confirmIdentityOfMdoe();
        User user = userRepository.findOneUserByEmail("mdoe@example.com");
        user.getSurfSecureId().put("phone-verified", true);
        userRepository.save(user);
        String id = user.getId();
        mongoTemplate.insert(registration(id));
        assertFalse(userRepository.findOneUserByEmail("mdoe@example.com").getSurfSecureId().isEmpty());

        given()
                .when()
                .pathParam("id", id)
                .body(Map.of("documentId", "A1B2C3"))
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .put("/myconext/api/servicedesk/users/{id}/reset-mfa")
                .then()
                .statusCode(200);

        User reset = userRepository.findOneUserByEmail("mdoe@example.com");
        assertTrue(reset.getSurfSecureId().isEmpty());
        Activity activity = reset.recentActivities(1).getFirst();
        assertEquals(ActivityEvent.MFA_RESET, activity.getEvent());
        assertEquals("Mary Doe", activity.getContext().get("name"));
        assertEquals("A1B2C3", activity.getContext().get("documentId"));
        //Without a registration the user can set up the app again
        assertTrue(registrationRepository.findRegistrationByUserId(id).isEmpty());
    }

    @Test
    void changeEmail() {
        confirmIdentityOfMdoe();
        String id = userRepository.findOneUserByEmail("mdoe@example.com").getId();

        requestEmailChange(id, "new@example.com", "A1B2C3", 200);
        //The email is only changed once the user confirms
        ChangeEmailHash changeEmailHash = changeEmailHashRepository.findByUserId(id).getFirst();
        assertEquals("new@example.com", changeEmailHash.getNewEmail());
        assertEquals("mdoe@example.com", userRepository.findById(id).orElseThrow().getEmail());

        confirmEmailChange(changeEmailHash.getHash(), 200);
        User user = userRepository.findById(id).orElseThrow();
        assertEquals("new@example.com", user.getEmail());
        Activity activity = user.recentActivities(1).getFirst();
        assertEquals(ActivityEvent.EMAIL_CHANGED, activity.getEvent());
        assertEquals("new@example.com", activity.getContext().get("email"));
        assertEquals("Mary Doe", activity.getContext().get("name"));
        assertEquals("A1B2C3", activity.getContext().get("documentId"));
        //The link can only be used once
        confirmEmailChange(changeEmailHash.getHash(), 403);
    }

    @Test
    void changeEmailRefused() {
        confirmIdentityOfMdoe();
        String id = userRepository.findOneUserByEmail("mdoe@example.com").getId();

        requestEmailChange(id, "jdoe@example.com", "A1B2C3", 409);
        requestEmailChange(id, "nope", "A1B2C3", 400);
        requestEmailChange(id, "new@example.com", "A1", 400);
        assertTrue(changeEmailHashRepository.findByUserId(id).isEmpty());
    }

    @Test
    void changeEmailOtherInstitution() {
        String id = userRepository.findOneUserByEmail("mdoe@example.com").getId();
        requestEmailChange(id, "new@example.com", "A1B2C3", 404);
    }

    @Test
    void confirmEmailChangeOnlyOfServiceDesk() {
        User user = userRepository.findOneUserByEmail("mdoe@example.com");
        //A change requested by the user itself needs a login
        changeEmailHashRepository.save(new ChangeEmailHash(user, "new@example.com", "self-service-hash"));
        confirmEmailChange("self-service-hash", 403);
        confirmEmailChange("unknown", 403);

        ChangeEmailHash expired = ChangeEmailHash.forServiceDesk(user, "new@example.com", "expired-hash", Map.of());
        changeEmailHashRepository.save(expired);
        mongoTemplate.updateFirst(Query.query(Criteria.where("hash").is("expired-hash")),
                Update.update("expiresIn", new Date(0)), ChangeEmailHash.class);
        confirmEmailChange("expired-hash", 403);
        assertEquals("mdoe@example.com", userRepository.findById(user.getId()).orElseThrow().getEmail());
    }

    private void requestEmailChange(String id, String email, String documentId, int expectedStatus) {
        given()
                .when()
                .pathParam("id", id)
                .body(Map.of("email", email, "documentId", documentId))
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .put("/myconext/api/servicedesk/users/{id}/email")
                .then()
                .statusCode(expectedStatus);
    }

    private void confirmEmailChange(String hash, int expectedStatus) {
        given()
                .when()
                .body(Map.of("hash", hash))
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .put("/myconext/api/sp/service-desk/confirm-email")
                .then()
                .statusCode(expectedStatus);
    }

    @Test
    void resetMfaInvalidDocumentId() {
        confirmIdentityOfMdoe();
        User user = userRepository.findOneUserByEmail("mdoe@example.com");
        user.getSurfSecureId().put("phone-verified", true);
        userRepository.save(user);
        given()
                .when()
                .pathParam("id", user.getId())
                .body(Map.of("documentId", "A1B2"))
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .put("/myconext/api/servicedesk/users/{id}/reset-mfa")
                .then()
                .statusCode(400);
        assertFalse(userRepository.findOneUserByEmail("mdoe@example.com").getSurfSecureId().isEmpty());
    }

    private Registration registration(String userId) {
        Registration registration = new Registration();
        registration.setUserId(userId);
        return registration;
    }

    @Test
    void resetMfaOtherInstitution() {
        User user = userRepository.findOneUserByEmail("mdoe@example.com");
        user.getSurfSecureId().put("phone-verified", true);
        userRepository.save(user);
        given()
                .when()
                .pathParam("id", user.getId())
                .body(Map.of("documentId", "A1B2C3"))
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .put("/myconext/api/servicedesk/users/{id}/reset-mfa")
                .then()
                .statusCode(404);
        assertFalse(userRepository.findOneUserByEmail("mdoe@example.com").getSurfSecureId().isEmpty());
    }

    @Test
    void unblockUserOtherInstitution() {
        String id = userRepository.findOneUserByEmail("mdoe@example.com").getId();
        given()
                .when()
                .pathParam("id", id)
                .put("/myconext/api/servicedesk/users/{id}/unblock")
                .then()
                .statusCode(404);
    }

    @Test
    void blockUserOtherInstitution() {
        String id = userRepository.findOneUserByEmail("mdoe@example.com").getId();
        given()
                .when()
                .pathParam("id", id)
                .body(Map.of("reason", "Reason"))
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .put("/myconext/api/servicedesk/users/{id}/block")
                .then()
                .statusCode(404);
        assertFalse(accountBlockRepository.isBlocked(id, INSTITUTION_GUID));
    }

    @Test
    void userDetailOtherInstitution() {
        //Not linked to the institution of the service desk member
        String id = userRepository.findOneUserByEmail("mdoe@example.com").getId();
        given()
                .when()
                .pathParam("id", id)
                .get("/myconext/api/servicedesk/users/{id}")
                .then()
                .statusCode(404);
    }

    /**
     * Users with eduID values (3 eduID's with one service each, so 6 login activities):
     * anna.jansen@example.com, bram.devries@example.com and cleo.bakker@example.com
     */
    private void seedUsers() {
        String[][] names = {
                {"Anna", "Jansen"}, {"Bram", "de Vries"}, {"Cleo", "Bakker"}, {"Daan", "Visser"},
                {"Eva", "Smit"}, {"Finn", "Meijer"}, {"Gina", "de Boer"}, {"Hugo", "Mulder"},
                {"Iris", "de Groot"}, {"Jan", "Jansen"}, {"Kim", "Bos"}, {"Lars", "Vos"},
                {"Mila", "Peters"}, {"Noah", "Hendriks"}, {"Olga", "van Dijk"}, {"Piet", "Dekker"},
                {"Quinn", "Jansen"}, {"Rosa", "Brouwer"}, {"Sam", "de Wit"}, {"Tess", "Dijkstra"},
                {"Uma", "Smits"}, {"Vera", "de Graaf"}, {"Wout", "van der Meer"}, {"Xena", "Kok"},
                {"Yara", "Jacobs"}, {"Zoe", "Willems"}, {"Aron", "Maas"}, {"Bo", "Prins"},
                {"Cas", "Koster"}, {"Dex", "Huisman"}};
        List<List<String>> affiliations = List.of(
                List.of("student"), List.of("employee"), List.of("student", "member"), List.of("faculty"),
                List.of("staff"), List.of("alum"), List.of(), List.of("affiliate"));
        Date now = new Date();
        Date expires = new Date(now.getTime() + 180L * 24 * 3600 * 1000);
        for (int i = 0; i < names.length; i++) {
            String given = names[i][0];
            String family = names[i][1];
            String email = given.toLowerCase() + "." + family.toLowerCase().replace(" ", "") + "@example.com";
            User user = new User("seed" + i, email, given, given, family, "eduid.nl", "en", (String) null, null);
            //The last 5 users are linked to another institution
            String org = i >= 25 ? "other.org" : "example.com";
            user.setLinkedAccounts(new ArrayList<>(List.of(new LinkedAccount("https://idp." + org, org,
                    "seed" + i + "@" + org, "subject" + i, given, family, affiliations.get(i % affiliations.size()),
                    List.of(), true, now, expires))));
            //Variety: 5 blocked, 9 with the app, 9 with a passkey, 7 with a password (some with both)
            if (i % 2 == 0 && i < 18) {
                user.getSurfSecureId().put(SURFSecureID.PHONE_VERIFIED, "+3161234567" + (i % 10));
            }
            if (i % 3 == 0 && i < 25) {
                user.setPublicKeyCredentials(new ArrayList<>(List.of(
                        new PublicKeyCredentials("id" + i, "credential" + i, "Passkey " + i))));
            }
            //7 users (and mdoe) have a password (users 0, 4, 8 ... 24), some of them also have an app or a passkey
            if (i % 4 == 0 && i < 25) {
                ReflectionTestUtils.setField(user, "password", "{bcrypt}seed-password-hash-" + i);
            }
            //The first 3 users have 3 eduID's, each for one service (as jdoe@example.com in users.json)
            if (i < 3) {
                for (int e = 0; e < 3; e++) {
                    user.getEduIDS().add(new EduID(UUID.randomUUID().toString(),
                            serviceProvider("https://sp" + e, "Service " + e, "Service NL " + e)));
                }
            }
            //Activities, so the user details have something to show. Every user gets at least the account creation
            user.addActivity(ActivityEvent.ACCOUNT_CREATED, Map.of("institution", "idin"));
            user.addActivity(ActivityEvent.INSTITUTION_LINKED, Map.of("institution", org));
            for (int a = 0; a < i % 8; a++) {
                user.addActivity(ActivityEvent.values()[(i + a) % 8 + 4], Map.of("name", "Seed " + a));
            }
            userRepository.save(user);
            if (i % 5 == 0 && i < 25) {
                insertBlock(userRepository.findOneUserByEmail(email).getId(), INSTITUTION_GUID);
            }
        }
    }

    /**
     * All flavors of users for the user tab of the service desk: the users of {@link #seedUsers()} plus the users
     * below. Their roles are in src/main/resources/invite/servicedesk_roles.json, by uid@schac_home_organization
     */
    private void seedUserTab() {
        seedUsers();
        //Half of the seeded users have an eduID targeted to the institution, for the others the uid is shown
        for (int i = 0; i < 30; i += 2) {
            User user = userRepository.findUserByUid("seed" + i).orElseThrow();
            user.getEduIDS().add(new EduID(UUID.randomUUID().toString(), institutionServiceProvider(INSTITUTION_GUID)));
            userRepository.save(user);
        }

        //For the identity check of the service desk: a control code is only possible without any linked account
        for (int i = 25; i < 30; i++) {
            User user = userRepository.findUserByUid("seed" + i).orElseThrow();
            user.getLinkedAccounts().clear();
            ControlCode controlCode = new ControlCode(user.getGivenName(), user.getFamilyName(), "11 Mar 1987");
            controlCode.setCode("1000" + i);
            controlCode.setCreatedAt(System.currentTimeMillis());
            user.setControlCode(controlCode);
            userRepository.save(user);
        }

        //Identity verified at the service desk, without and with roles and a chosen name that differs
        tabUser("sd-verified", "Femke", "Verified", user -> verify(user, IdpScoping.serviceDesk, "employee"));
        tabUser("sd-verified-roles", "Alexander", "Contractor", user -> {
            user.setChosenName("Sander");
            verify(user, IdpScoping.serviceDesk);
        });
        //Identity verified by an external source
        tabUser("sd-eherkenning", "Erik", "Herkenning", user -> verify(user, IdpScoping.eherkenning, "member"));
        tabUser("sd-idin", "Ingrid", "Bankier", user -> verify(user, IdpScoping.idin));
        //Both a linked account and a verified identity
        tabUser("sd-linked-and-verified", "Lotte", "Dubbel", user -> {
            link(user, "example.com", "student");
            verify(user, IdpScoping.serviceDesk, "employee");
        });
        //Linked to more than one institution, only the affiliations of example.com are shown
        tabUser("sd-multi-linked", "Mees", "Meervoud", user -> {
            link(user, "example.com", "faculty");
            link(user, "other.org", "student");
        });
        //MFA
        tabUser("sd-recovery-code", "Rik", "Herstel", user -> {
            link(user, "example.com", "student");
            user.getSurfSecureId().put(SURFSecureID.RECOVERY_CODE, "12345678");
        });
        tabUser("sd-all-mfa", "Maud", "Alles", user -> {
            link(user, "example.com", "staff");
            allMfaMethods(user);
        });
        //Display
        tabUser("sd-affiliations", "Aaf", "Veelzijdig", user -> link(user, "example.com",
                "student@example.com", "employee@example.com", "member@example.com", "faculty@example.com",
                "staff@example.com", "alum@example.com", "affiliate@example.com"));
        tabUser("sd-long-name", "Maximiliaan-Alexander", "van den Heuvel tot Beichlingen-Westerhuis",
                user -> link(user, "example.com", "employee"));
        tabUser("sd-diacritics", "Zoë", "Ångström-Ñuñez", user -> link(user, "example.com", "student"));
        //Blocks: lifted, lifted and blocked again, and blocked by another institution
        User unblocked = tabUser("sd-unblocked", "Okke", "Vrij", user -> link(user, "example.com", "student"));
        liftedBlock(unblocked.getId());
        User reblocked = tabUser("sd-reblocked", "Herman", "Herhaling", user -> link(user, "example.com", "student"));
        liftedBlock(reblocked.getId());
        insertBlock(reblocked.getId(), INSTITUTION_GUID);
        User blockedElsewhere = tabUser("sd-blocked-elsewhere", "Elza", "Elders",
                user -> link(user, "example.com", "employee"));
        insertBlock(blockedElsewhere.getId(), "other-institution-guid");

        //Only a role in Invite: without anything else, and with everything but a linked account of example.com
        tabUser("sd-guest", "Gijs", "Gast", "surfguest.nl", user -> {
        });
        User blockedGuest = tabUser("sd-guest-blocked", "Greet", "Geblokkeerd", user -> {
            link(user, "other.org", "employee");
            allMfaMethods(user);
        });
        insertBlock(blockedGuest.getId(), INSTITUTION_GUID);

        //Not in the user overview: no linked account, and no role or only a role of another institution
        tabUser("sd-no-role", "Nina", "Niemand", user -> {
        });
        tabUser("sd-other-institution-role", "Otto", "Overkant", user -> link(user, "other.org", "student"));
    }

    private User tabUser(String uid, String givenName, String familyName, Consumer<User> customizer) {
        return tabUser(uid, givenName, familyName, "eduid.nl", customizer);
    }

    private User tabUser(String uid, String givenName, String familyName, String schacHomeOrganization,
                         Consumer<User> customizer) {
        User user = new User(uid, uid + "@example.com", givenName, givenName, familyName, schacHomeOrganization, "en",
                (String) null, null);
        user.addActivity(ActivityEvent.ACCOUNT_CREATED, Map.of("institution", "idin"));
        customizer.accept(user);
        return userRepository.save(user);
    }

    private void link(User user, String organization, String... affiliations) {
        Date now = new Date();
        Date expires = new Date(now.getTime() + 180L * 24 * 3600 * 1000);
        user.getLinkedAccounts().add(new LinkedAccount("https://idp." + organization, organization,
                user.getUid() + "@" + organization, "subject-" + user.getUid(), user.getGivenName(), user.getFamilyName(),
                List.of(affiliations), List.of(), true, now, expires));
        user.addActivity(ActivityEvent.INSTITUTION_LINKED, Map.of("institution", organization));
    }

    private void verify(User user, IdpScoping idpScoping, String... affiliations) {
        ControlCode controlCode = new ControlCode(user.getGivenName(), user.getFamilyName(), "11 Mar 1987");
        controlCode.setDocumentId("QWERTY");
        ExternalLinkedAccount account = attributeMapper.createFromControlCode(controlCode);
        ReflectionTestUtils.setField(account, "idpScoping", idpScoping);
        //Needed for validated names with idin
        ReflectionTestUtils.setField(account, "initials", user.getGivenName().substring(0, 1));
        account.setSchacHomeOrganization("example.com");
        account.setAffiliations(List.of(affiliations));
        user.getExternalLinkedAccounts().add(account);
        user.addActivity(ActivityEvent.IDENTITY_VERIFIED, Map.of("institution", idpScoping.name()));
    }

    private void allMfaMethods(User user) {
        user.getSurfSecureId().put(SURFSecureID.PHONE_VERIFIED, "+31612345678");
        user.setPublicKeyCredentials(new ArrayList<>(List.of(
                new PublicKeyCredentials("id-" + user.getUid(), "credential-" + user.getUid(), "Passkey"))));
        ReflectionTestUtils.setField(user, "password", "{bcrypt}seed-password-hash");
    }

    private void liftedBlock(String userId) {
        insertBlock(userId, INSTITUTION_GUID);
        assertTrue(accountBlockRepository.unblock(userId, INSTITUTION_GUID,
                new AccountBlock.Actor("actor", "actor@example.com", "Actor"), "Resolved"));
    }

    private void confirmIdentityOfMdoe() {
        ControlCode controlCode = given()
                .when()
                .pathParam("code", "12345")
                .get("/myconext/api/servicedesk/user/{code}")
                .as(ControlCode.class);
        controlCode.setDayOfBirth("11 Mar 1987");
        controlCode.setDocumentId("QWERTY");
        given()
                .when()
                .body(controlCode)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .put("/myconext/api/servicedesk/approve")
                .then()
                .statusCode(201);
    }

    private void block(String id, String reason, int expectedStatus) {
        given()
                .when()
                .pathParam("id", id)
                .body(Map.of("reason", reason))
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .put("/myconext/api/servicedesk/users/{id}/block")
                .then()
                .statusCode(expectedStatus);
    }

    private void unblock(String id, String reason, int expectedStatus) {
        given()
                .when()
                .pathParam("id", id)
                .body(Map.of("reason", reason))
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .put("/myconext/api/servicedesk/users/{id}/unblock")
                .then()
                .statusCode(expectedStatus);
    }

    @Test
    void serviceDeskMemberWithoutSecOpsIsLimited() {
        //The same user as provisioned by the LocalDevelopmentAuthenticationFilter, but not a member of SecOps
        ExternalUser member = new ExternalUser("mdoe", "mdoe@example.com", "Mary", "Doe", "example.com", null);
        member.setServiceDeskMember(true);
        externalUserRepository.save(member);

        String userId = userRepository.findOneUserByEmail("mdoe@example.com").getId();
        block(userId, "Fraud", 403);
        unblock(userId, "Resolved", 403);
        given().when().get("/myconext/api/servicedesk/stats").then().statusCode(403);

        given().when().get("/myconext/api/servicedesk/me").then()
                .statusCode(200)
                .body("serviceDeskMember", equalTo(true))
                .body("serviceDeskSecOps", equalTo(false));
        given().when().get("/myconext/api/servicedesk/users").then().statusCode(200);
        given().when().get("/myconext/api/servicedesk/user/12345").then().statusCode(200);
    }

    private void insertBlock(String userId, String institutionGuid) {
        assertTrue(accountBlockRepository.block(new AccountBlock(userId, institutionGuid, "example.com", "Seed",
                new AccountBlock.Actor("actor", "actor@example.com", "Actor"))));
    }

    private ServiceDeskUserSearchResult search(Map<String, String> queryParams) {
        return given()
                .when()
                .queryParams(queryParams)
                .get("/myconext/api/servicedesk/users")
                .as(ServiceDeskUserSearchResult.class);
    }
}
