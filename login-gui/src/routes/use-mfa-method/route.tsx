import { type ComponentType, useState } from 'react';
import { Navigate, useNavigate, useSearchParams } from 'react-router';

import { handleArrowKeyNavigation } from '@myconext/shared-gui';
import { DeviceMobileIcon, KeyIcon } from '@phosphor-icons/react';
import type { IconProps } from '@phosphor-icons/react';
import {
    AlertDialog,
    AlertDialogAction,
    AlertDialogContent,
    AlertDialogDescription,
    AlertDialogFooter,
    AlertDialogHeader,
    AlertDialogTitle,
    Button,
} from '@surfnet/curve-react';
import { useQuery } from '@tanstack/react-query';

import {
    configQueryOptions,
    useMfaMethodsByHash,
    useServiceNameByHash,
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
    const [confirmingAbort, setConfirmingAbort] = useState(false);

    const { data: methods, isPending, isError } = useMfaMethodsByHash(hash);
    const { data: userInfo } = useUserInfoByHash(hash);
    const { data: config } = useQuery(configQueryOptions);
    const { data: service } = useServiceNameByHash(hash);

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
                proceedUrl &&
                service && (
                    <>
                        <p>{I18n.t('useMfaMethod.cannotUseApp')}</p>
                        <Button
                            variant="link"
                            type="button"
                            className={styles.abort}
                            data-testid="use-mfa-method-abort"
                            onClick={() => setConfirmingAbort(true)}
                        >
                            {I18n.t('useMfaMethod.abort')}
                        </Button>
                        <AlertDialog
                            open={confirmingAbort}
                            onOpenChange={setConfirmingAbort}
                        >
                            <AlertDialogContent>
                                <AlertDialogHeader>
                                    <AlertDialogTitle>
                                        {I18n.t(
                                            'useMfaMethod.abortWarningTitle',
                                        )}
                                    </AlertDialogTitle>
                                    <AlertDialogDescription>
                                        {I18n.t('useMfaMethod.abortWarning', {
                                            serviceName: service.name,
                                        })}
                                    </AlertDialogDescription>
                                </AlertDialogHeader>
                                <AlertDialogFooter
                                    onKeyDown={handleArrowKeyNavigation}
                                >
                                    <Button
                                        type="button"
                                        variant="outline"
                                        data-testid="use-mfa-method-confirm-abort"
                                        onClick={() => {
                                            window.location.href = proceedUrl;
                                        }}
                                    >
                                        {I18n.t('useMfaMethod.confirmAbort')}
                                    </Button>
                                    <AlertDialogAction
                                        onClick={() =>
                                            setConfirmingAbort(false)
                                        }
                                        autoFocus
                                    >
                                        {I18n.t('useMfaMethod.cancelAbort')}
                                    </AlertDialogAction>
                                </AlertDialogFooter>
                            </AlertDialogContent>
                        </AlertDialog>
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
