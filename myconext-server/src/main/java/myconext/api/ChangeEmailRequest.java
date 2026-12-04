package myconext.api;

/**
 * @param email      the new email address of the user
 * @param documentId the last 6 characters of the identity document of the user, as checked by the service desk member
 */
public record ChangeEmailRequest(String email, String documentId) {
}
