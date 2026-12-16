package myconext.model;

import com.yubico.webauthn.data.ByteArray;
import com.yubico.webauthn.data.PublicKeyCredentialDescriptor;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.Date;

@Getter
@NoArgsConstructor
public class PublicKeyCredentials implements Serializable {

    private String identifier;
    private String credential;
    private String name;
    @Schema(type = "integer", format = "int64", example = "1634813554997")
    private Date createdAt;
    // Null for registrations that existed before the status was introduced
    private PasskeyRegistrationStatus status;

    public PublicKeyCredentials(PublicKeyCredentialDescriptor publicKeyCredentialDescriptor, ByteArray publicKeyCredential, String name) {
        this(publicKeyCredentialDescriptor.getId().getBase64Url(), publicKeyCredential.getBase64Url(), name);
    }

    public PublicKeyCredentials(String identifier, String credential, String name) {
        this.identifier = identifier;
        this.credential = credential;
        this.name = name;
        this.createdAt = new Date();
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setStatus(PasskeyRegistrationStatus status) {
        this.status = status;
    }
}
