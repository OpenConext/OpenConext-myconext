import type { ComponentType } from 'react';
import { Navigate, useNavigate, useSearchParams } from 'react-router';

import { DeviceMobileIcon, KeyIcon } from '@phosphor-icons/react';
import type { IconProps } from '@phosphor-icons/react';
import { Button } from '@surfnet/curve-react';
import { useQuery } from '@tanstack/react-query';

import {
    configQueryOptions,
    useMfaMethodsByHash,
    useUserInfoByHash,
} from '../../api';
import {
    ErrorAlert,
    ItemList,
    LoginContainer,
    Spinner,
} from '../../components';
import I18n from '../../locale/I18n';
import {
    type LoginMethod,
    isLoginMethod,
    loginMethodPath,
} from '../../utils/loginMethods';
import { getProceedUrl } from '../../utils/sso';
import styles from './route.module.scss';

type MfaMethod = Extract<LoginMethod, 'useApp' | 'useWebAuthn'>;

const MFA_ICONS: Record<MfaMethod, ComponentType<IconProps>> = {
    useApp: DeviceMobileIcon,
    useWebAuthn: KeyIcon,
};

const isMfaMethod = (method: string): method is MfaMethod =>
    isLoginMethod(method) && method in MFA_ICONS;

export default function UseMfaMethod() {
    const navigate = useNavigate();
    const [searchParams] = useSearchParams();
    const hash = searchParams.get('h') ?? '';
    const id = searchParams.get('id') ?? '';

    const { data: methods, isPending, isError } = useMfaMethodsByHash(hash);
    const { data: userInfo } = useUserInfoByHash(hash);
    const { data: config } = useQuery(configQueryOptions);

    if (!hash || !id) {
        return <Navigate to="/expired" replace />;
    }

    const options = methods?.filter(isMfaMethod) ?? [];
    const proceedUrl = getProceedUrl(searchParams, config?.magicLinkUrl ?? '');

    const selectMethod = (method: MfaMethod) => {
        // TODO: the app option is not wired up yet
        if (method !== 'useWebAuthn' || !userInfo?.email) {
            return;
        }
        navigate(loginMethodPath(method, id), {
            state: { email: userInfo.email },
        });
    };

    return (
        <LoginContainer
            title={I18n.t('useMfaMethod.title')}
            description={I18n.t('useMfaMethod.description')}
            footer={
                proceedUrl && (
                    <>
                        <p>{I18n.t('useMfaMethod.cannotUseApp')}</p>
                        <Button
                            variant="link"
                            type="button"
                            className={styles.abort}
                            data-testid="use-mfa-method-abort"
                            onClick={() => {
                                window.location.href = proceedUrl;
                            }}
                        >
                            {I18n.t('useMfaMethod.abort')}
                        </Button>
                    </>
                )
            }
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
                            onClick: () => selectMethod(option),
                        }))}
                    />
                )
            )}
            {isError && <ErrorAlert>{I18n.t('useMfaMethod.error')}</ErrorAlert>}
        </LoginContainer>
    );
}
