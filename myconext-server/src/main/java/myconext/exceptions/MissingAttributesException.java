package myconext.exceptions;

import org.springframework.security.core.AuthenticationException;

/**
 * Thrown during the OIDC login when the identity provider did not release all required attributes. Being an
 * AuthenticationException, it is handled by the failure handler of the OAuth2 login.
 */
public class MissingAttributesException extends AuthenticationException {

    public MissingAttributesException(String message) {
        super(message);
    }
}
