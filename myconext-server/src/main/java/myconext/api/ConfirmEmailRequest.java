package myconext.api;

/**
 * @param hash the hash from the link in the mail
 */
public record ConfirmEmailRequest(String hash) {
}
