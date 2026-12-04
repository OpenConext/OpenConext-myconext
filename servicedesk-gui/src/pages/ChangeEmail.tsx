import { type FormEvent, useState } from 'react';
import { Navigate, useNavigate, useParams } from 'react-router-dom';

import { toast } from 'sonner';

import {
    Button,
    Field,
    FieldDescription,
    FieldError,
    FieldLabel,
    Input,
    Separator,
    Spinner,
} from '@surfnet/curve-react';

import { type ServiceDeskUserDetail, changeEmail } from '../api';
import { IdentityDocumentCheck } from '../components/IdentityDocumentCheck';
import { PageHeader } from '../components/PageHeader';
import I18n from '../locale/I18n';
import { useUserDetail } from '../utils/useUserDetail';
import { userName } from '../utils/user';
import './ChangeEmail.scss';
import './IdentityCheck.scss';

const EMAIL = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

// the server refuses an address that is in use, or of a forbidden or disposable domain
const ERRORS: Record<number, string> = {
    403: 'changeEmail.notAllowed',
    409: 'changeEmail.duplicate',
    412: 'changeEmail.notAllowed',
};

type NewEmailFormProps = {
    user: ServiceDeskUserDetail;
    documentId: string;
    cancel: () => void;
};

const NewEmailForm = ({ user, documentId, cancel }: NewEmailFormProps) => {
    const [email, setEmail] = useState('');
    const [pending, setPending] = useState(false);
    const [error, setError] = useState('');
    const newEmail = email.trim();
    const same = newEmail.toLowerCase() === user.email.toLowerCase();

    const save = async (event: FormEvent) => {
        event.preventDefault();
        if (!EMAIL.test(newEmail) || same) {
            setError(same ? 'changeEmail.same' : 'changeEmail.invalid');
            return;
        }
        setPending(true);
        setError('');
        try {
            await changeEmail(user.id, newEmail, documentId);
            toast.success(I18n.t('changeEmail.sentToast', { email: newEmail }));
            cancel();
        } catch (e) {
            setError(
                (e instanceof Response && ERRORS[e.status]) ||
                    'changeEmail.error',
            );
            setPending(false);
        }
    };

    return (
        <form
            className="change-email"
            noValidate
            onSubmit={(e) => void save(e)}
        >
            <div className="change-email__current">
                <span>{I18n.t('changeEmail.current')}</span>
                <strong>{user.email}</strong>
            </div>
            <Field>
                <FieldLabel htmlFor="new-email">
                    {I18n.t('changeEmail.newEmail')}
                </FieldLabel>
                <FieldDescription id="new-email-info">
                    {I18n.t('changeEmail.info')}
                </FieldDescription>
                <Input
                    id="new-email"
                    type="email"
                    autoFocus
                    autoComplete="off"
                    aria-describedby="new-email-info"
                    aria-invalid={!!error}
                    value={email}
                    onChange={(event) => {
                        setEmail(event.target.value);
                        setError('');
                    }}
                />
                {error && <FieldError>{I18n.t(error)}</FieldError>}
            </Field>
            <Separator />
            <div className="change-email__actions">
                <Button
                    type="button"
                    variant="outline"
                    size="lg"
                    className="identity-check__button"
                    onClick={cancel}
                >
                    {I18n.t('changeEmail.cancel')}
                </Button>
                <Button
                    type="submit"
                    size="lg"
                    className="identity-check__button"
                    disabled={!newEmail || pending}
                >
                    {I18n.t('changeEmail.save')}
                </Button>
            </div>
        </form>
    );
};

export const ChangeEmail = () => {
    const { id = '' } = useParams();
    const navigate = useNavigate();
    const { user, failed } = useUserDetail(id);
    // set once the identity is checked
    const [documentId, setDocumentId] = useState('');
    const userPath = `/users/${encodeURIComponent(id)}`;
    const back = () => void navigate(userPath);

    // the user details show what is wrong
    if (failed) {
        return <Navigate replace to={userPath} />;
    }
    if (!user) {
        return <Spinner className="loading" />;
    }

    return (
        <main className="page-main identity-check">
            <PageHeader
                subtitle={I18n.t('changeEmail.forUser', {
                    name: userName(user),
                })}
            >
                {I18n.t(
                    documentId ? 'changeEmail.formTitle' : 'changeEmail.title',
                )}
            </PageHeader>
            <div className="identity-check__content">
                {documentId ? (
                    <NewEmailForm
                        user={user}
                        documentId={documentId}
                        cancel={back}
                    />
                ) : (
                    <IdentityDocumentCheck
                        user={user}
                        confirmLabel={I18n.t('changeEmail.proceed')}
                        back={back}
                        onConfirm={setDocumentId}
                    />
                )}
            </div>
        </main>
    );
};
