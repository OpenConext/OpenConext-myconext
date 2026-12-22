import { Navigate, useNavigate, useSearchParams } from 'react-router';

import { useMutation } from '@tanstack/react-query';

import {
    ExpiredStepupRegistrationError,
    registerStepupSecurityKey,
} from '../../api';
import { ErrorAlert, LoadingButton, LoginContainer } from '../../components';
import I18n from '../../locale/I18n';
import styles from './route.module.scss';

export default function SetupWebAuthn() {
    const navigate = useNavigate();
    const [searchParams] = useSearchParams();
    const hash = searchParams.get('h') ?? '';

    const {
        mutate: startRegistration,
        isPending,
        isSuccess,
        isError,
    } = useMutation({
        mutationFn: () => registerStepupSecurityKey(hash),
        onSuccess: (location) => {
            window.location.href = location;
        },
        onError: (error) => {
            if (error instanceof ExpiredStepupRegistrationError) {
                navigate('/expired', { replace: true });
            }
        },
    });

    if (!hash) {
        return <Navigate to="/expired" replace />;
    }

    return (
        <LoginContainer
            title={I18n.t('setupWebAuthn.title')}
            description={I18n.t('setupWebAuthn.description')}
            headerAlign="start"
        >
            <div className={styles.content}>
                {isError && (
                    <ErrorAlert>{I18n.t('addWebAuthn.error')}</ErrorAlert>
                )}
                <LoadingButton
                    type="button"
                    loading={isPending || isSuccess}
                    autoFocus
                    data-testid="setup-webauthn-submit"
                    onClick={() => startRegistration()}
                >
                    {I18n.t('addWebAuthn.submit')}
                </LoadingButton>
            </div>
        </LoginContainer>
    );
}
