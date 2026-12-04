import { apiFetch } from './apiFetch';

export type ActivityEvent =
    | 'ACCOUNT_CREATED'
    | 'NAME_UPDATED'
    | 'LANGUAGE_CHANGED'
    | 'EMAIL_CHANGED'
    | 'PASSWORD_ADDED'
    | 'PASSWORD_UPDATED'
    | 'PASSWORD_DELETED'
    | 'PASSKEY_ADDED'
    | 'PASSKEY_RENAMED'
    | 'PASSKEY_DELETED'
    | 'APP_ACTIVATED'
    | 'APP_DEACTIVATED'
    | 'RECOVERY_METHOD_CHANGED'
    | 'INSTITUTION_LINKED'
    | 'INSTITUTION_REMOVED'
    | 'PREFERRED_INSTITUTION_CHANGED'
    | 'IDENTITY_VERIFIED'
    | 'IDENTITY_REMOVED'
    | 'CONTROL_CODE_CREATED'
    | 'CONTROL_CODE_DELETED'
    | 'CONTROL_CODE_REJECTED'
    | 'SERVICE_REMOVED'
    | 'TOKENS_REMOVED'
    // recorded by the service desk of an institution
    | 'BLOCKED_ACCOUNT'
    | 'DEBLOCKED_ACCOUNT'
    | 'MFA_RESET'
    // never recorded by the server, derived on the client from the user data
    | 'SERVICE_FIRST_LOGIN'
    | 'SERVICE_LAST_LOGIN';

export type Activity = {
    userId: string;
    event: ActivityEvent;
    // epoch milliseconds
    dateTime: number | string;
    // language-neutral values for the placeholders of the event translation
    context: Record<string, string>;
};

export const fetchActivities = () =>
    apiFetch<Activity[]>('/myconext/api/sp/activities');
