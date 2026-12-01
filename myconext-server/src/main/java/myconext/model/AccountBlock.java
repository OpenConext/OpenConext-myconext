package myconext.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.io.Serializable;
import java.util.Date;

/**
 * A block of the eduID account of a user for all services of one institution. A block is never removed, only
 * deactivated with removedAt, so the history of all blocks of a user is kept. A user has at most one active block
 * per institution, enforced by a unique partial index in MongoMapping.
 * <p>
 * The blocks are stored in their own collection, and not in the user document, so they are never shown to the user,
 * not overwritten by a save of a stale user document and not removed when the user removes an eduID or service.
 * The blocks of a user are removed when the user is deleted.
 */
@Getter
@NoArgsConstructor
@Document(collection = "account_blocks")
public class AccountBlock implements Serializable {

    public static final int MAX_REASON_LENGTH = 1024;

    @Id
    private String id;
    @JsonIgnore
    private String userId;
    //The institution GUID in Manage, which is also the coin:institution_guid of the services of the institution
    private String institutionGuid;
    //The schacHomeOrganization of the service desk member at the time of the block, for display only
    private String schacHomeOrganization;
    private String reason;
    @Schema(type = "integer", format = "int64", example = "1634813554997")
    private Date createdAt;
    private Actor createdBy;
    //Null as long as the block is active
    @Schema(type = "integer", format = "int64", example = "1634813554997")
    private Date removedAt;
    private Actor removedBy;
    private String removalReason;

    /**
     * Snapshot of the service desk member that created or removed a block
     */
    public record Actor(String id, String eduPersonPrincipalName, String name) implements Serializable {
    }

    public AccountBlock(String userId, String institutionGuid, String schacHomeOrganization, String reason, Actor createdBy) {
        this.userId = userId;
        this.institutionGuid = institutionGuid;
        this.schacHomeOrganization = schacHomeOrganization;
        this.reason = reason;
        this.createdBy = createdBy;
        this.createdAt = new Date();
    }

    public boolean isActive() {
        return removedAt == null;
    }

}
