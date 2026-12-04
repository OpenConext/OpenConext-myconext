package myconext.api;

/**
 * @param documentId the last 6 characters of the identity document of the user, as checked by the service desk member
 */
public record MfaResetRequest(String documentId) {
}
