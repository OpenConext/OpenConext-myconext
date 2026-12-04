import { createApiFetch } from '@myconext/shared-gui';

import I18n from '../locale/I18n';
import type { Config, ControlCode, User } from '../stores/AppStore';

const apiFetch = createApiFetch({
    getLocale: () => I18n.locale,
    reloadOnSessionLoss: true,
});

//Users
export const me = () => apiFetch<User>('/myconext/api/servicedesk/me');

export const configuration = () => apiFetch<Config>('/config');

export const logout = () => apiFetch('/myconext/api/servicedesk/logout');

//Service Desk
export const getUserControlCode = (code: string) =>
    apiFetch<ControlCode>(`/myconext/api/servicedesk/user/${code}`);

export const validateDate = (dayOfBirth?: string) =>
    apiFetch<boolean>(
        `/myconext/api/servicedesk/validate?dayOfBirth=${encodeURIComponent(dayOfBirth ?? '')}`,
    );

export const convertUserControlCode = (
    firstName: string,
    lastName: string,
    dayOfBirth: string,
    code: string,
    documentId: string,
    userUid: string,
) =>
    apiFetch('/myconext/api/servicedesk/approve', {
        method: 'PUT',
        body: { firstName, lastName, dayOfBirth, code, documentId, userUid },
        keepOnUnauthorized: true,
    });

// the control code is no longer valid after a rejection
export const rejectUserControlCode = (code: string, userUid: string) =>
    apiFetch<{ userViewable: boolean }>('/myconext/api/servicedesk/reject', {
        method: 'PUT',
        body: { code, userUid },
        keepOnUnauthorized: true,
    });

export type ServiceDeskUser = {
    id: string;
    uid: string;
    // the eduID targeted to the institution of the service desk member, or the uid if there is none
    eduId: string;
    name: string;
    email: string;
    blocked: boolean;
    mfaMethods: string[];
    affiliations: string[];
    roles: string[];
};

export type ServiceDeskUserSearchResult = {
    users: ServiceDeskUser[];
    total: number;
    page: number;
    pageSize: number;
};

export type UserSearchParams = {
    query?: string;
    mfa?: string[];
    affiliation?: string[];
    role?: string[];
    blocked?: boolean;
    sort?: 'name' | 'email';
    direction?: 'asc' | 'desc';
    page?: number;
    size?: number;
};

// the names of the roles in Invite of the institution of the service desk member
export const getRoles = () =>
    apiFetch<string[]>('/myconext/api/servicedesk/roles');

export const searchUsers = ({
    mfa = [],
    affiliation = [],
    role = [],
    ...params
}: UserSearchParams) => {
    const searchParams = new URLSearchParams();
    Object.entries(params).forEach(([key, value]) => {
        if (value !== undefined && value !== '') {
            searchParams.set(key, String(value));
        }
    });
    mfa.forEach((method) => searchParams.append('mfa', method));
    affiliation.forEach((value) => searchParams.append('affiliation', value));
    role.forEach((value) => searchParams.append('role', value));
    return apiFetch<ServiceDeskUserSearchResult>(
        `/myconext/api/servicedesk/users?${searchParams.toString()}`,
    );
};

export type ActivityEntry = {
    userId: string;
    event: string;
    dateTime: number;
    context: Record<string, string>;
};

// the service desk member that created or removed a block
export type BlockActor = {
    id: string;
    eduPersonPrincipalName: string;
    name: string;
};

// a block of the eduID for all services of the institution, removed blocks are kept
export type AccountBlock = {
    id: string;
    institutionGuid: string;
    schacHomeOrganization: string;
    reason: string;
    createdAt: number;
    createdBy: BlockActor;
    removedAt?: number;
    removedBy?: BlockActor;
    removalReason?: string;
    active: boolean;
};

// the maximum length of the reason of a (removal of a) block
export const MAX_BLOCK_REASON_LENGTH = 1024;

export type ServiceDeskUserDetail = {
    id: string;
    uid: string;
    eduPersonPrincipalName: string;
    email: string;
    givenName?: string;
    familyName?: string;
    chosenName?: string;
    dateOfBirth?: number;
    namesVerified: boolean;
    blocked: boolean;
    // all blocks for the institution of the service desk member, most recent first
    blocks: AccountBlock[];
    mfaMethods: string[];
    affiliations: string[];
    verifiedBy: string[];
    activities: ActivityEntry[];
    // the names of the linked account at the institution of the service desk member
    institutionGivenName?: string;
    institutionFamilyName?: string;
};

export const getUserDetail = (id: string) =>
    apiFetch<ServiceDeskUserDetail>(
        `/myconext/api/servicedesk/users/${encodeURIComponent(id)}`,
    );

export const blockUser = (id: string, reason: string) =>
    apiFetch(
        `/myconext/api/servicedesk/users/${encodeURIComponent(id)}/block`,
        {
            method: 'PUT',
            body: { reason },
        },
    );

export type ServiceDeskStats = {
    // the month (yyyy-MM) of the first entry in added
    firstMonth: string | null;
    // the accounts without a creation date
    baseline: number;
    // the new accounts per month, from firstMonth until the current month
    added: number[];
};

export const getStats = () =>
    apiFetch<ServiceDeskStats>('/myconext/api/servicedesk/stats');

export const unblockUser = (id: string, reason: string) =>
    apiFetch(
        `/myconext/api/servicedesk/users/${encodeURIComponent(id)}/unblock`,
        {
            method: 'PUT',
            body: { reason },
        },
    );

// sends a link to the new address, the email changes once the user confirms
export const changeEmail = (id: string, email: string, documentId: string) =>
    apiFetch(
        `/myconext/api/servicedesk/users/${encodeURIComponent(id)}/email`,
        {
            method: 'PUT',
            body: { email, documentId },
        },
    );

// removes the eduID app of the user, after the identity document is checked
export const resetMfa = (id: string, documentId: string) =>
    apiFetch(
        `/myconext/api/servicedesk/users/${encodeURIComponent(id)}/reset-mfa`,
        {
            method: 'PUT',
            body: { documentId },
        },
    );
