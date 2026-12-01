import { useParams } from 'react-router';

import { Button } from '@surfnet/curve-react';
import { useQuery } from '@tanstack/react-query';

import { configQueryOptions, useBlockedService } from '../../api';
import {
    ErrorAlert,
    LoadingLoginContainer,
    LoginContainer,
} from '../../components';
import I18n from '../../locale/I18n.ts';

// The login is stopped because the institution of the service blocked the eduID, see AccountBlockGuard in the server
export default function Blocked() {
    const { id = '' } = useParams();
    const { data: config, isPending: configPending } =
        useQuery(configQueryOptions);
    const { data: blocked, isPending, isError } = useBlockedService(id);

    if (configPending || isPending) {
        return <LoadingLoginContainer title={I18n.t('blocked.title')} />;
    }

    const homeUrl = config?.baseDomain ? `https://${config.baseDomain}` : null;
    const institution =
        (I18n.locale === 'nl' && blocked?.institutionNameNl) ||
        blocked?.institutionName;
    const params = {
        institution: institution ?? '',
        serviceName: blocked?.serviceName ?? '',
    };

    return (
        <LoginContainer title={I18n.t('blocked.title')}>
            <ErrorAlert variant="danger">
                <span data-testid="blocked-info">
                    {isError
                        ? I18n.t('blocked.unknown')
                        : I18n.t(
                              institution
                                  ? 'blocked.info'
                                  : 'blocked.infoNoInstitution',
                              params,
                          )}
                </span>
            </ErrorAlert>
            {!isError && (
                <>
                    <p data-testid="blocked-active">
                        {I18n.t('blocked.active')}
                    </p>
                    <p data-testid="blocked-contact">
                        {I18n.t(
                            institution
                                ? 'blocked.contact'
                                : 'blocked.contactNoInstitution',
                            params,
                        )}
                    </p>
                </>
            )}
            {homeUrl && (
                <Button
                    type="button"
                    data-testid="blocked-back"
                    onClick={() => {
                        window.location.href = homeUrl;
                    }}
                >
                    {I18n.t('blocked.back')}
                </Button>
            )}
        </LoginContainer>
    );
}
