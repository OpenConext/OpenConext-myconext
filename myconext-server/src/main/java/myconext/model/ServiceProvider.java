package myconext.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Transient;

import java.util.Date;

@Setter
@Getter
@NoArgsConstructor
public class ServiceProvider extends RemoteProvider {

    private String homeUrl;
    @Schema(type = "integer", format = "int64", example = "1634813554997")
    private Date createdAt = new Date();
    @Schema(type = "integer", format = "int64", example = "1634813554997")
    private Date lastLogin;
    //The coin:institution_guid in Manage, as institutionGuid is overridden by the eduIDInstitutionGuid if present.
    //Only known for services fetched from Manage, so never stored nor returned
    @Transient
    @JsonIgnore
    private String coinInstitutionGuid;

    public ServiceProvider(RemoteProvider remoteProvider, String homeUrl) {
        super(remoteProvider.getEntityId(),
                remoteProvider.getName(),
                remoteProvider.getNameNl(),
                remoteProvider.getInstitutionGuid(),
                remoteProvider.getLogoUrl());
        this.homeUrl = homeUrl;
    }
}
