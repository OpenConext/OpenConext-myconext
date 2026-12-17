import { Navigate, useSearchParams } from 'react-router';

import { LoginContainer } from '../../components';
import I18n from '../../locale/I18n';

export default function SetupWebAuthn() {
    const [searchParams] = useSearchParams();
    const hash = searchParams.get('h') ?? '';

    if (!hash) {
        return <Navigate to="/expired" replace />;
    }

    return (
        <LoginContainer
            title={I18n.t('setupWebAuthn.title')}
            description={I18n.t('setupWebAuthn.description')}
            headerAlign="start"
        />
    );
}
