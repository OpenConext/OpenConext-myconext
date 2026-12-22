import type {
    CredentialCreationOptionsJSON,
    PublicKeyCredentialWithAttestationJSON,
} from '@github/webauthn-json';
import { create } from '@github/webauthn-json';

import { apiFetch } from '../utils/apiFetch.ts';

export type WebAuthnRegistrationOptions = NonNullable<
    CredentialCreationOptionsJSON['publicKey']
>;

export type WebAuthnRegistrationFinishResponse = {
    location: string;
};

export class InvalidRegistrationTokenError extends Error {}

export type SecurityKeyRegistration =
    | { status: 'registered'; location: string }
    | { status: 'alreadyRegistered' };

export const webAuthnStartRegistration = (token: string) =>
    apiFetch<WebAuthnRegistrationOptions>(
        '/myconext/api/idp/security/webauthn/registration?new=true',
        { method: 'POST', body: { token } },
    );

export const webAuthnStartStepupRegistration = (hash: string) =>
    apiFetch('/myconext/api/idp/security/webauthn/stepup-registration', {
        method: 'POST',
        body: { hash },
    });

// `credentials` is a JSON *string*: the server parses it itself.
export const webAuthnFinishRegistration = (
    token: string,
    name: string,
    credentials: string,
    request: WebAuthnRegistrationOptions,
) =>
    apiFetch<WebAuthnRegistrationFinishResponse>(
        '/myconext/api/idp/security/webauthn/registration?new=true',
        { method: 'PUT', body: { token, name, credentials, request } },
    );

// Register

// The three steps are inherently sequential: the browser needs the server's
// challenge, and the server needs the browser's credentials.
export const registerSecurityKey = async (
    token: string,
    name: string,
): Promise<SecurityKeyRegistration> => {
    let request: WebAuthnRegistrationOptions;
    try {
        request = await webAuthnStartRegistration(token);
    } catch {
        throw new InvalidRegistrationTokenError();
    }

    let credentials: PublicKeyCredentialWithAttestationJSON;
    try {
        credentials = await create({ publicKey: request });
    } catch (error) {
        if (
            error instanceof DOMException &&
            error.name === 'InvalidStateError'
        ) {
            return { status: 'alreadyRegistered' };
        }
        console.error('WebAuthn credential creation failed', error);
        throw error;
    }

    const { location } = await webAuthnFinishRegistration(
        token,
        name,
        // rawId is not supported server-side
        JSON.stringify({ ...credentials, rawId: undefined }),
        request,
    );
    return { status: 'registered', location };
};
