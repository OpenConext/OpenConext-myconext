package myconext.model;

/**
 * The reason for a block, required, or for the removal of a block, optional
 */
public record AccountBlockRequest(String reason) {
}
