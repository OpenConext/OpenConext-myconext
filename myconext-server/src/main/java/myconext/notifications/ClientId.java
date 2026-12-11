package myconext.notifications;

import lombok.Getter;

/**
 * The client ids as configured in application.yml. Spring Boot's relaxed enum binding maps
 * <code>eduid-login</code> to <code>EDUID_LOGIN</code>; the original value is kept for use as basic auth username.
 */
@Getter
public enum ClientId {

    EDUID_LOGIN("eduid-login"),
    EDUID_MIJN("eduid-mijn");

    private final String clientId;

    ClientId(String clientId) {
        this.clientId = clientId;
    }
}
