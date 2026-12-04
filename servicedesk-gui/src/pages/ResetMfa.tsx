import { useState } from 'react';
import { Navigate, useNavigate, useParams } from 'react-router-dom';

import { toast } from 'sonner';

import { Spinner } from '@surfnet/curve-react';

import { type ServiceDeskUserDetail, resetMfa } from '../api';
import { IdentityDocumentCheck } from '../components/IdentityDocumentCheck';
import { PageHeader } from '../components/PageHeader';
import { ResetMfaDialog } from '../components/ResetMfaDialog';
import I18n from '../locale/I18n';
import { useUserDetail } from '../utils/useUserDetail';
import { userName } from '../utils/user';
import './IdentityCheck.scss';

type ResetMfaCheckProps = {
    user: ServiceDeskUserDetail;
    back: () => void;
};

const ResetMfaCheck = ({ user, back }: ResetMfaCheckProps) => {
    // set once the identity is checked, the removal is then confirmed
    const [documentId, setDocumentId] = useState('');
    const [pending, setPending] = useState(false);
    const [failed, setFailed] = useState(false);
    const name = userName(user);

    const reset = async () => {
        setPending(true);
        setFailed(false);
        try {
            await resetMfa(user.id, documentId);
            toast.success(I18n.t('userDetail.mfaResetToast', { name }));
            back();
        } catch {
            setFailed(true);
            setPending(false);
        }
    };

    return (
        <main className="page-main identity-check">
            <PageHeader subtitle={I18n.t('resetMfa.forUser', { name })}>
                {I18n.t('resetMfa.title')}
            </PageHeader>
            <div className="identity-check__content">
                <IdentityDocumentCheck
                    user={user}
                    confirmLabel={I18n.t('resetMfa.confirm')}
                    confirmVariant="destructive"
                    back={back}
                    onConfirm={(value) => {
                        setFailed(false);
                        setDocumentId(value);
                    }}
                />
            </div>
            {documentId && (
                <ResetMfaDialog
                    isPending={pending}
                    isError={failed}
                    onConfirm={() => void reset()}
                    onClose={() => setDocumentId('')}
                />
            )}
        </main>
    );
};

export const ResetMfa = () => {
    const { id = '' } = useParams();
    const navigate = useNavigate();
    const { user, failed } = useUserDetail(id);
    const userPath = `/users/${encodeURIComponent(id)}`;

    // only the eduID app can be removed, the user details show what is wrong otherwise
    if (failed || (user && !user.mfaMethods.includes('app'))) {
        return <Navigate replace to={userPath} />;
    }
    if (!user) {
        return <Spinner className="loading" />;
    }
    return <ResetMfaCheck user={user} back={() => void navigate(userPath)} />;
};
