package myconext.model;

import java.util.Map;
import java.time.temporal.ChronoUnit;
import java.time.Instant;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;

@NoArgsConstructor
@Getter
@Document(collection = "change_email_hashes")
public class ChangeEmailHash implements Serializable {

    public static final int SERVICE_DESK_EXPIRY_HOURS = 24;

    @Id
    private String id;

    private String hash;

    private OneTimeLoginCode oneTimeLoginCode;

    @Schema(type = "integer", format = "int64", example = "1634813554997")
    private Date expiresIn;

    private String userId;

    private String newEmail;

    /**
     * Only for a change requested by a service desk member: the details of that member and of the identity check, as
     * recorded in the activity once the change is confirmed. These changes can be confirmed without logging in
     */
    private Map<String, String> serviceDeskContext;

    public ChangeEmailHash(User user, String newEmail, String hash) {
        this(user, newEmail, hash, null);
    }

    public ChangeEmailHash(User user, String newEmail, String hash, OneTimeLoginCode oneTimeLoginCode) {
        this.userId = user.getId();
        this.newEmail = newEmail;
        this.hash = hash;
        this.oneTimeLoginCode = oneTimeLoginCode;
        this.expiresIn = Date.from(LocalDateTime.now().plusMinutes(10).atZone(ZoneId.systemDefault()).toInstant());
    }

    public static ChangeEmailHash forServiceDesk(User user, String newEmail, String hash,
                                                 Map<String, String> serviceDeskContext) {
        ChangeEmailHash changeEmailHash = new ChangeEmailHash(user, newEmail, hash);
        changeEmailHash.serviceDeskContext = serviceDeskContext;
        changeEmailHash.expiresIn = Date.from(Instant.now().plus(SERVICE_DESK_EXPIRY_HOURS, ChronoUnit.HOURS));
        return changeEmailHash;
    }

    @JsonIgnore
    public boolean isExpired() {
        return expiresIn.toInstant().isBefore(Instant.now());
    }
}
