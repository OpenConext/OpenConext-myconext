package myconext.api;

import myconext.model.User;
import myconext.model.ChangeEmailHash;
import myconext.crypto.HashGenerator;
import myconext.exceptions.DuplicateUserEmailException;
import myconext.cron.DisposableEmailProviders;
import myconext.security.EmailDomainGuard;
import myconext.mail.MailBox;
import myconext.repository.AuthenticationRequestRepository;
import myconext.repository.PasswordResetHashRepository;
import myconext.repository.ChangeEmailHashRepository;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import lombok.Getter;
import myconext.activity.ActivityContext;
import myconext.exceptions.ConflictException;
import myconext.exceptions.ForbiddenException;
import myconext.exceptions.InvalidInputException;
import myconext.exceptions.RemoteException;
import myconext.exceptions.UserNotFoundException;
import myconext.invite.Invite;
import myconext.manage.Manage;
import myconext.model.*;
import myconext.repository.ExternalUserRepository;
import myconext.repository.ServiceDeskScope;
import myconext.repository.ServiceDeskUserRepository;
import myconext.repository.UserRepository;
import myconext.verify.AttributeMapper;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.util.StringUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.*;

import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;


@RestController
@RequestMapping(value = {"/myconext/api/servicedesk"})
public class ServiceDeskController {

    private static final Log LOG = LogFactory.getLog(ServiceDeskController.class);
    private static final Pattern DOCUMENT_ID_PATTERN = Pattern.compile("[a-zA-Z0-9]{6}");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    @Getter
    private final UserRepository userRepository;
    private final ExternalUserRepository externalUserRepository;
    private final ServiceDeskUserRepository serviceDeskUserRepository;
    private final AttributeMapper attributeMapper;
    private final Manage manage;
    private final Invite invite;
    private final Set<String> eduIDSchacHomeOrganizations;
    private final ChangeEmailHashRepository changeEmailHashRepository;
    private final PasswordResetHashRepository passwordResetHashRepository;
    private final AuthenticationRequestRepository authenticationRequestRepository;
    private final MailBox mailBox;
    private final EmailDomainGuard emailDomainGuard;
    private final DisposableEmailProviders disposableEmailProviders;

    /**
     * The users shown to a service desk member: the users with a (external) linked account for the institution, and
     * the users with a role of the institution in Invite. The roles are by eduperson_principal_name, which is
     * uid@schac_home_organization for eduID users
     */
    private record InstitutionScope(ServiceDeskScope scope, Map<String, List<String>> rolesByEppn) {
    }

    public ServiceDeskController(UserRepository userRepository,
                                 ExternalUserRepository externalUserRepository,
                                 ServiceDeskUserRepository serviceDeskUserRepository,
                                 AttributeMapper attributeMapper,
                                 Manage manage,
                                 Invite invite,
                                 ChangeEmailHashRepository changeEmailHashRepository,
                                 PasswordResetHashRepository passwordResetHashRepository,
                                 AuthenticationRequestRepository authenticationRequestRepository,
                                 MailBox mailBox,
                                 EmailDomainGuard emailDomainGuard,
                                 DisposableEmailProviders disposableEmailProviders,
                                 @Value("${schac_home_organizations}") String eduIDSchacHomeOrganizations) {
        this.userRepository = userRepository;
        this.externalUserRepository = externalUserRepository;
        this.serviceDeskUserRepository = serviceDeskUserRepository;
        this.attributeMapper = attributeMapper;
        this.manage = manage;
        this.invite = invite;
        this.changeEmailHashRepository = changeEmailHashRepository;
        this.passwordResetHashRepository = passwordResetHashRepository;
        this.authenticationRequestRepository = authenticationRequestRepository;
        this.mailBox = mailBox;
        this.emailDomainGuard = emailDomainGuard;
        this.disposableEmailProviders = disposableEmailProviders;
        this.eduIDSchacHomeOrganizations = Stream.of(eduIDSchacHomeOrganizations.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .map(String::toLowerCase)
                .collect(Collectors.toUnmodifiableSet());
    }

    @GetMapping("/me")
    public ResponseEntity<ExternalUser> me(Authentication authentication) {
        String userId = (String) ((OidcUser) authentication.getPrincipal()).getClaims().get("id");
        ExternalUser user = this.externalUserRepository.findById(userId).orElseThrow(() -> new UserNotFoundException(userId));

        return ResponseEntity.ok(user);
    }

    @GetMapping("/users")
    @Operation(summary = "Search users",
            description = "Search the users with a linked account for the institution of the logged in service desk member")
    public ResponseEntity<ServiceDeskUserSearchResult> searchUsers(
            Authentication authentication,
            @RequestParam(value = "query", required = false) String query,
            @RequestParam(value = "mfa", required = false) List<String> mfaMethods,
            @RequestParam(value = "affiliation", required = false) List<String> affiliations,
            HttpServletRequest request,
            @RequestParam(value = "blocked", required = false) Boolean blocked,
            @RequestParam(value = "sort", required = false, defaultValue = "name") String sort,
            @RequestParam(value = "direction", required = false, defaultValue = "asc") String direction,
            @RequestParam(value = "page", required = false, defaultValue = "0") int page,
            @RequestParam(value = "size", required = false, defaultValue = "10") int size) {
        String userId = (String) ((OidcUser) authentication.getPrincipal()).getClaims().get("id");
        ExternalUser serviceDeskMember = this.externalUserRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));

        InstitutionScope scope = institutionScope(serviceDeskMember);
        //Not bound as List, as that splits on a comma, which can be part of the name of a role
        String[] roles = request.getParameterValues("role");
        ServiceDeskUserFilter filter = new ServiceDeskUserFilter(query, mfaMethods, affiliations,
                roles == null ? List.of() : List.of(roles), blocked);
        //The users with a role are part of the query, so the filters, sorting, total and paging include them
        return ResponseEntity.ok(serviceDeskUserRepository.search(scope.scope(), scope.rolesByEppn(), filter, sort,
                !"desc".equalsIgnoreCase(direction), page, size));
    }

    @GetMapping("/roles")
    @Operation(summary = "Roles",
            description = "The names of the roles in Invite of the institution of the logged in service desk member")
    public ResponseEntity<List<String>> roles(Authentication authentication) {
        String userId = (String) ((OidcUser) authentication.getPrincipal()).getClaims().get("id");
        ExternalUser serviceDeskMember = this.externalUserRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));

        return ResponseEntity.ok(institutionScope(serviceDeskMember).rolesByEppn().values().stream()
                .flatMap(List::stream)
                .distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList());
    }

    private InstitutionScope institutionScope(ExternalUser serviceDeskMember) {
        String schacHomeOrganization = serviceDeskMember.getSchacHomeOrganization();
        //The roles in Invite and the account blocks are coupled to the organization GUID of the institution in Manage
        String institutionGuid = null;
        if (StringUtils.hasText(schacHomeOrganization)) {
            LOG.info(String.format("Asking Manage for the identity provider with domain name %s", schacHomeOrganization));
            Optional<IdentityProvider> identityProvider = manage.findIdentityProviderByDomainName(schacHomeOrganization);
            LOG.info(identityProvider
                    .map(idp -> String.format("Manage returned identity provider %s for domain name %s",
                            idp.getEntityId(), schacHomeOrganization))
                    .orElseGet(() -> String.format("Manage returned no identity provider for domain name %s",
                            schacHomeOrganization)));
            institutionGuid = identityProvider
                    .map(IdentityProvider::getInstitutionGuid)
                    .filter(StringUtils::hasText)
                    .orElse(null);
        } else {
            LOG.info(String.format("No schacHomeOrganization for service desk member %s", serviceDeskMember.getEmail()));
        }
        Map<String, List<String>> rolesByEppn = Map.of();
        if (institutionGuid != null) {
            LOG.info(String.format("Asking Invite for the roles of the organization with institutionGuid %s", institutionGuid));
            rolesByEppn = invite.rolesByOrganizationGUID(institutionGuid);
            LOG.info(String.format("Invite returned %s users with a role for institutionGuid %s",
                    rolesByEppn.size(), institutionGuid));
        } else {
            LOG.info(String.format("No institutionGuid for schacHomeOrganization %s of service desk member %s",
                    schacHomeOrganization, serviceDeskMember.getEmail()));
        }
        return new InstitutionScope(new ServiceDeskScope(schacHomeOrganization, institutionGuid, roleUids(rolesByEppn)),
                rolesByEppn);
    }

    /**
     * The uids of the eduID users, the eppn of an eduID user is uid@schac_home_organization of eduID
     */
    private Set<String> roleUids(Map<String, List<String>> rolesByEppn) {
        return rolesByEppn.keySet().stream()
                .map(eppn -> {
                    int indexOfAt = eppn.lastIndexOf('@');
                    if (indexOfAt <= 0 || !eduIDSchacHomeOrganizations.contains(
                            eppn.substring(indexOfAt + 1).toLowerCase())) {
                        return null;
                    }
                    return eppn.substring(0, indexOfAt);
                })
                .filter(StringUtils::hasText)
                .collect(Collectors.toUnmodifiableSet());
    }

    @GetMapping("/stats")
    @Operation(summary = "Stats",
            description = "The number of eduID accounts in time and the services they are logged into, for the institution of the logged in service desk member")
    public ResponseEntity<ServiceDeskStats> stats(Authentication authentication) {
        String userId = (String) ((OidcUser) authentication.getPrincipal()).getClaims().get("id");
        ExternalUser serviceDeskMember = this.externalUserRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));

        return ResponseEntity.ok(serviceDeskUserRepository.stats(serviceDeskMember.getSchacHomeOrganization()));
    }

    @GetMapping("/users/{id}")
    @Operation(summary = "User details",
            description = "All details of a user with a linked account for the institution of the logged in service desk member")
    public ResponseEntity<ServiceDeskUserDetail> userDetail(Authentication authentication,
                                                            @PathVariable("id") String id) {
        String userId = (String) ((OidcUser) authentication.getPrincipal()).getClaims().get("id");
        ExternalUser serviceDeskMember = this.externalUserRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));

        //Users of other institutions are not found
        InstitutionScope scope = institutionScope(serviceDeskMember);
        return ResponseEntity.ok(serviceDeskUserRepository.findDetail(id, scope.scope())
                .orElseThrow(() -> new UserNotFoundException(id)));
    }

    @PutMapping("/users/{id}/block")
    @Operation(summary = "Block user",
            description = "Block the access of a user to all services of the institution of the logged in service desk member. " +
                    "The reason is required. Returns 409 if the user is already blocked")
    public ResponseEntity<StatusResponse> blockUser(Authentication authentication,
                                                    @PathVariable("id") String id,
                                                    @RequestBody AccountBlockRequest request) {
        String userId = (String) ((OidcUser) authentication.getPrincipal()).getClaims().get("id");
        ExternalUser serviceDeskMember = this.externalUserRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));
        String reason = reason(request, true);

        //Users of other institutions are not found
        ServiceDeskScope scope = blockScope(serviceDeskMember);
        handleBlockResult(serviceDeskUserRepository.block(id, scope, reason, actor(serviceDeskMember),
                ActivityContext.actor(serviceDeskMember.getId(), serviceDeskMember.getName())), id, "already blocked");
        LOG.info(String.format("Service desk member %s blocked user %s", serviceDeskMember.getEmail(), id));
        return ResponseEntity.ok(new StatusResponse(HttpStatus.OK.value()));
    }

    @PutMapping("/users/{id}/unblock")
    @Operation(summary = "Unblock user",
            description = "Lift the block of a user for the institution of the logged in service desk member. The block " +
                    "is kept in the history. The reason is optional. Returns 409 if the user is not blocked")
    public ResponseEntity<StatusResponse> unblockUser(Authentication authentication,
                                                      @PathVariable("id") String id,
                                                      @RequestBody(required = false) AccountBlockRequest request) {
        String userId = (String) ((OidcUser) authentication.getPrincipal()).getClaims().get("id");
        ExternalUser serviceDeskMember = this.externalUserRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));
        String reason = reason(request, false);

        //Users of other institutions are not found
        ServiceDeskScope scope = blockScope(serviceDeskMember);
        handleBlockResult(serviceDeskUserRepository.unblock(id, scope, reason, actor(serviceDeskMember),
                ActivityContext.actor(serviceDeskMember.getId(), serviceDeskMember.getName())), id, "not blocked");
        LOG.info(String.format("Service desk member %s unblocked user %s", serviceDeskMember.getEmail(), id));
        return ResponseEntity.ok(new StatusResponse(HttpStatus.OK.value()));
    }

    @PutMapping("/users/{id}/reset-mfa")
    @Operation(summary = "Reset MFA",
            description = "Remove the eduID app of a user with a linked account for the institution of the logged in service desk member, " +
                    "after which the user can set up the app again. The last 6 characters of the checked identity document are required")
    public ResponseEntity<StatusResponse> resetMfa(Authentication authentication,
                                                   @PathVariable("id") String id,
                                                   @RequestBody MfaResetRequest request) {
        String userId = (String) ((OidcUser) authentication.getPrincipal()).getClaims().get("id");
        ExternalUser serviceDeskMember = this.externalUserRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));

        String documentId = documentId(request.documentId());

        //Users of other institutions are not found
        InstitutionScope scope = institutionScope(serviceDeskMember);
        Map<String, String> context = ActivityContext.actor(serviceDeskMember.getId(), serviceDeskMember.getName());
        context.put(ActivityContext.DOCUMENT_ID, documentId);
        if (!serviceDeskUserRepository.resetMfa(id, scope.scope(), context)) {
            throw new UserNotFoundException(id);
        }
        LOG.info(String.format("Service desk member %s reset the MFA of user %s", serviceDeskMember.getEmail(), id));
        return ResponseEntity.ok(new StatusResponse(HttpStatus.OK.value()));
    }

    @PutMapping("/users/{id}/email")
    @Operation(summary = "Change email",
            description = "Request to change the email of a user with a linked account for the institution of the logged in " +
                    "service desk member. A link is sent to the new address, the email is changed once the user confirms " +
                    "with that link, for which no login is needed. The last 6 characters of the checked identity document " +
                    "are required. Returns 409 if the email is already in use")
    public ResponseEntity<StatusResponse> changeEmail(Authentication authentication,
                                                      @PathVariable("id") String id,
                                                      @RequestBody ChangeEmailRequest request) {
        String userId = (String) ((OidcUser) authentication.getPrincipal()).getClaims().get("id");
        ExternalUser serviceDeskMember = this.externalUserRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));

        String documentId = documentId(request.documentId());
        String newEmail = request.email() != null ? request.email().trim() : "";
        if (!EMAIL_PATTERN.matcher(newEmail).matches()) {
            throw new InvalidInputException("A valid email address is required");
        }
        emailDomainGuard.enforceIsAllowed(newEmail);
        disposableEmailProviders.verifyDisposableEmailProviders(newEmail);

        //Users of other institutions are not found
        User user = serviceDeskUserRepository.findManagedUser(id, institutionScope(serviceDeskMember).scope())
                .orElseThrow(() -> new UserNotFoundException(id));
        if (userRepository.findUserByEmail(newEmail).isPresent()) {
            throw new DuplicateUserEmailException("There already exists a user with email " + newEmail);
        }

        //Outstanding password requests are sent to the old email, which the user may not control anymore
        passwordResetHashRepository.deleteAll(passwordResetHashRepository.findByUserId(user.getId()));
        changeEmailHashRepository.deleteByUserId(user.getId());

        Map<String, String> context = ActivityContext.actor(serviceDeskMember.getId(), serviceDeskMember.getName());
        context.put(ActivityContext.DOCUMENT_ID, documentId);
        String hashValue = HashGenerator.hash();
        changeEmailHashRepository.save(ChangeEmailHash.forServiceDesk(user, newEmail, hashValue, context));
        mailBox.sendServiceDeskUpdateEmail(user, newEmail, hashValue);
        authenticationRequestRepository.deleteByUserId(user.getId());

        LOG.info(String.format("Service desk member %s requested an email change of user %s",
                serviceDeskMember.getEmail(), id));
        return ResponseEntity.ok(new StatusResponse(HttpStatus.OK.value()));
    }

    private ServiceDeskScope blockScope(ExternalUser serviceDeskMember) {
        ServiceDeskScope scope = institutionScope(serviceDeskMember).scope();
        if (!scope.canBlock()) {
            //Blocks are enforced for the services of the institution by its GUID in Manage
            throw new ForbiddenException(String.format("The institution %s of service desk member %s is not known in Manage",
                    scope.schacHomeOrganization(), serviceDeskMember.getEmail()));
        }
        return scope;
    }

    private static String reason(AccountBlockRequest request, boolean required) {
        String reason = request != null && StringUtils.hasText(request.reason()) ? request.reason().trim() : null;
        if (required && reason == null) {
            throw new InvalidInputException("The reason of a block is required");
        }
        if (reason != null && reason.length() > AccountBlock.MAX_REASON_LENGTH) {
            throw new InvalidInputException("The reason exceeds " + AccountBlock.MAX_REASON_LENGTH + " characters");
        }
        return reason;
    }

    private static String documentId(String documentId) {
        if (documentId == null || !DOCUMENT_ID_PATTERN.matcher(documentId).matches()) {
            throw new InvalidInputException("The last 6 characters of the identity document are required");
        }
        return documentId;
    }

    private static AccountBlock.Actor actor(ExternalUser serviceDeskMember) {
        return new AccountBlock.Actor(serviceDeskMember.getId(), serviceDeskMember.getEduPersonPrincipalName(),
                serviceDeskMember.getName());
    }

    private static void handleBlockResult(ServiceDeskUserRepository.BlockResult result, String id, String conflict) {
        switch (result) {
            case USER_NOT_FOUND -> throw new UserNotFoundException(id);
            case CONFLICT -> throw new ConflictException(String.format("User %s is %s", id, conflict));
            case DONE -> {
            }
        }
    }

    @GetMapping("/logout")
    @Operation(summary = "Logout",
            description = "Logout the current logged in user")
    public ResponseEntity<StatusResponse> logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        SecurityContextHolder.getContext().setAuthentication(null);
        SecurityContextHolder.clearContext();
        return ResponseEntity.ok(new StatusResponse(HttpStatus.OK.value()));
    }

    @GetMapping("/user/{code}")
    public ResponseEntity<ControlCode> getUserControlCode(@PathVariable("code") String code) {
        LOG.debug("Fetching user with controlCode: " + code);

        User user = userRepository.findByControlCode_Code(code)
                .orElseThrow(() -> new UserNotFoundException(String.format("No user found with controlCode %s", code)));
        ControlCode controlCode = user.getControlCode();
        controlCode.setUserUid(user.getUid());
        controlCode.setUserId(user.getId());

        return ResponseEntity.ok(controlCode);
    }

    @GetMapping("/validate")
    public ResponseEntity<Boolean> validateDate(@RequestParam("dayOfBirth") String dayOfBirth) {
        LOG.debug("Validate date: " + dayOfBirth);

        Date date = AttributeMapper.parseDate(dayOfBirth);
        return ResponseEntity.ok(date != null);
    }

    @PutMapping("/approve")
    public ResponseEntity<ExternalLinkedAccount> convertUserControlCode(Authentication authentication,
                                                                        @RequestBody ControlCode controlCode) {
        try {
            return doConvertUserControlCode(authentication, controlCode);
        } catch (RuntimeException e) {
            ResponseStatus annotation = AnnotationUtils.getAnnotation(e.getClass(), ResponseStatus.class);
            HttpStatus status = annotation != null ? annotation.value() : HttpStatus.BAD_REQUEST;
            //This will log the reference to correlate to the user mail
            throw new RemoteException(status, e.getMessage(), e);
        }
    }

    @PutMapping("/reject")
    @Operation(summary = "Reject identity",
            description = "Reject the identity document of a user, which invalidates the control code of the user. " +
                    "Returns whether the service desk member can view the details of the user")
    public ResponseEntity<Map<String, Boolean>> rejectUserControlCode(Authentication authentication,
                                                                @RequestBody ControlCode controlCode) {
        String userId = (String) ((OidcUser) authentication.getPrincipal()).getClaims().get("id");
        ExternalUser serviceDeskMember = this.externalUserRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));
        String code = controlCode.getCode();
        User user = userRepository.findByControlCode_Code(code)
                .orElseThrow(() -> new UserNotFoundException(String.format("No user found with controlCode %s", code)));
        if (!user.getUid().equals(controlCode.getUserUid())) {
            throw new ForbiddenException("User UID's do not match");
        }

        user.setControlCode(null);
        user.addActivity(ActivityEvent.CONTROL_CODE_REJECTED,
                ActivityContext.actor(serviceDeskMember.getId(), serviceDeskMember.getName()));
        userRepository.save(user);

        LOG.info(String.format("Service desk member %s rejected the identity of user %s",
                serviceDeskMember.getEmail(), user.getEmail()));
        //A rejected user has no linked account, so is often not one of the users of the institution
        boolean userViewable = serviceDeskUserRepository
                .findDetail(user.getId(), institutionScope(serviceDeskMember).scope())
                .isPresent();
        return ResponseEntity.ok(Map.of("userViewable", userViewable));
    }

    private ResponseEntity<ExternalLinkedAccount> doConvertUserControlCode(Authentication authentication, ControlCode controlCode) throws RuntimeException {
        String code = controlCode.getCode();
        User user = userRepository.findByControlCode_Code(code)
                .orElseThrow(() -> new UserNotFoundException(String.format("No user found with controlCode %s", code)));

        if (!user.getExternalLinkedAccounts().isEmpty() || !user.getLinkedAccounts().isEmpty()) {
            throw new ForbiddenException("User has already linked-accounts: " + user.getEmail());
        }
        if (!user.getUid().equals(controlCode.getUserUid())) {
            throw new ForbiddenException("User UID's do not match");
        }

        String userUid = Optional.ofNullable(
                        ((OidcUser) authentication.getPrincipal()).getClaimAsStringList("uids"))
                .filter(l -> !l.isEmpty())
                .map(List::getFirst)
                .orElseThrow(() -> new ForbiddenException("Missing 'uids' claim"));

        ExternalUser serviceDeskMember = this.externalUserRepository.findUserByUid(userUid).orElseThrow(() -> new UserNotFoundException(userUid));

        LOG.info(String.format("Adding external linked account for service desk for user %s by user %s",
                user.getEmail(), serviceDeskMember.getEmail()));

        ExternalLinkedAccount externalLinkedAccount = attributeMapper.createFromControlCode(controlCode);
        externalLinkedAccount.setSchacHomeOrganization(serviceDeskMember.getSchacHomeOrganization());
        user.getExternalLinkedAccounts().add(externalLinkedAccount);
        //The controlCode is now invalid as already used
        user.setControlCode(null);

        userRepository.save(user);

        return ResponseEntity.status(HttpStatus.CREATED).body(externalLinkedAccount);
    }

}
