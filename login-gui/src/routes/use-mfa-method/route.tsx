import type { ComponentType } from 'react';
import { Navigate, useSearchParams } from 'react-router';

import { DeviceMobileIcon, KeyIcon } from '@phosphor-icons/react';
import type { IconProps } from '@phosphor-icons/react';
import { useQuery } from '@tanstack/react-query';

import {
    ErrorAlert,
    ItemList,
    LoginContainer,
    Spinner,
} from '../../components';
import I18n from '../../locale/I18n';
import { apiFetch } from '../../utils/apiFetch';
import { type LoginMethod, isLoginMethod } from '../../utils/loginMethods';

type MfaMethod = Extract<LoginMethod, 'useApp' | 'useWebAuthn'>;

const MFA_ICONS: Record<MfaMethod, ComponentType<IconProps>> = {
    useApp: DeviceMobileIcon,
    useWebAuthn: KeyIcon,
};

const isMfaMethod = (method: string): method is MfaMethod =>
    isLoginMethod(method) && method in MFA_ICONS;

// Todo: use the helpers in the api folder
// The redirect from the server only carries the hash, so the email is resolved from it.
const fetchEmailByHash = async (hash: string): Promise<string> => {
    const { email } = await apiFetch<{ email: string }>(
        `/myconext/api/idp/me/${encodeURIComponent(hash)}`,
    );
    return email;
};

const fetchMfaMethods = async (email: string): Promise<string[]> =>
    apiFetch<string[]>('/myconext/api/idp/service/email?filterMfa=true', {
        method: 'POST',
        body: { email },
    });

export default function UseMfaMethod() {
    const [searchParams] = useSearchParams();
    const hash = searchParams.get('h') ?? '';

    const {
        data: methods,
        isPending,
        isError,
    } = useQuery({
        queryKey: ['mfaMethodsByHash', hash],
        queryFn: async () => fetchMfaMethods(await fetchEmailByHash(hash)),
        enabled: hash !== '',
        retry: false,
    });

    if (!hash) {
        return <Navigate to="/expired" replace />;
    }

    const options = methods?.filter(isMfaMethod) ?? [];

    return (
        <LoginContainer
            title={I18n.t('useMfaMethod.title')}
            description={I18n.t('useMfaMethod.description')}
        >
            {isPending ? (
                <Spinner />
            ) : (
                methods && (
                    <ItemList
                        items={options.map((option) => ({
                            key: option,
                            icon: MFA_ICONS[option],
                            label: I18n.t(`useMfaMethod.${option}`),
                            // Listing only for now: starting a method needs the authentication request id, which the redirect doesn't provide.
                            onClick: () => undefined,
                        }))}
                    />
                )
            )}
            {isError && <ErrorAlert>{I18n.t('useMfaMethod.error')}</ErrorAlert>}
        </LoginContainer>
    );
}
