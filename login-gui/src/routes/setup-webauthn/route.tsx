import { type SubmitEvent, useState } from 'react';
import { Navigate, useNavigate, useSearchParams } from 'react-router';

import { Field, FieldLabel, Input } from '@surfnet/curve-react';
import { useMutation } from '@tanstack/react-query';

import {
    ExpiredStepupRegistrationError,
    SecurityKeyAlreadyRegisteredError,
    registerStepupSecurityKey,
} from '../../api';
import { ErrorAlert, LoadingButton, LoginContainer } from '../../components';
import I18n from '../../locale/I18n';
import styles from './route.module.scss';

export default function SetupWebAuthn() {
    const navigate = useNavigate();
    const [searchParams] = useSearchParams();
    const hash = searchParams.get('h') ?? '';
    const [name, setName] = useState('');

    const {
        mutate: startRegistration,
        isPending,
        isSuccess,
        isError,
        error,
    } = useMutation({
        mutationFn: (passkeyName: string) =>
            registerStepupSecurityKey(hash, passkeyName),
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

    const isSubmitting = isPending || isSuccess;
    const isValidForm = name.trim() !== '';

    const handleSubmit = (e: SubmitEvent<HTMLFormElement>) => {
        e.preventDefault();
        if (isSubmitting || !isValidForm) {
            return;
        }
        startRegistration(name.trim());
    };

    return (
        <LoginContainer
            title={I18n.t('setupWebAuthn.title')}
            description={I18n.t('setupWebAuthn.description')}
            headerAlign="start"
            onBack={() => navigate(`/app-required?${searchParams.toString()}`)}
            backLabel={I18n.t('setupWebAuthn.back')}
        >
            <form className={styles.content} onSubmit={handleSubmit}>
                <Field>
                    <FieldLabel htmlFor="passkeyName">
                        {I18n.t('setupWebAuthn.name')}
                    </FieldLabel>
                    <Input
                        id="passkeyName"
                        data-testid="setup-webauthn-name"
                        autoFocus
                        spellCheck={false}
                        placeholder={I18n.t('setupWebAuthn.namePlaceholder')}
                        value={name}
                        disabled={isSubmitting}
                        onChange={(e) => setName(e.target.value)}
                    />
                </Field>
                {isError && (
                    <ErrorAlert>
                        {error instanceof SecurityKeyAlreadyRegisteredError
                            ? I18n.t('addWebAuthn.error.keyAlreadyExist')
                            : I18n.t('addWebAuthn.error.generic')}
                    </ErrorAlert>
                )}
                <LoadingButton
                    type="submit"
                    loading={isSubmitting}
                    disabled={!isValidForm}
                    data-testid="setup-webauthn-submit"
                >
                    {I18n.t('addWebAuthn.submit')}
                </LoadingButton>
            </form>
        </LoginContainer>
    );
}
