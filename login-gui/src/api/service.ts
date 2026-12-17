import { useQuery } from '@tanstack/react-query';

import { apiFetch } from '../utils/apiFetch.ts';
import { fetchUserInfoByHash } from './userInfo';

const SERVICE_NAME_STALE_TIME_MS = 5 * 60 * 1000;

export type ServiceName = {
    name: string;
};

// Service name
export const fetchServiceName = async (id: string): Promise<ServiceName> =>
    apiFetch<ServiceName>(
        `/myconext/api/idp/service/name/${encodeURIComponent(id)}`,
    );
export const useServiceName = (id: string, enabled = true) =>
    useQuery({
        queryKey: ['serviceName', id],
        queryFn: () => fetchServiceName(id),
        enabled: enabled && id !== '',
        staleTime: SERVICE_NAME_STALE_TIME_MS,
    });

// Service name by hash
export const fetchServiceNameByHash = async (
    hash: string,
): Promise<ServiceName> =>
    apiFetch<ServiceName>(
        `/myconext/api/idp/service/hash/${encodeURIComponent(hash)}`,
    );
export const useServiceNameByHash = (hash: string, enabled = true) =>
    useQuery({
        queryKey: ['serviceNameByHash', hash],
        queryFn: () => fetchServiceNameByHash(hash),
        enabled: enabled && hash !== '',
        staleTime: SERVICE_NAME_STALE_TIME_MS,
    });

// The service and institution of a login that is stopped, because the institution blocked the eduID
export type BlockedService = {
    serviceName?: string;
    institutionName?: string;
    institutionNameNl?: string;
};

export const fetchBlockedService = async (
    id: string,
): Promise<BlockedService> =>
    apiFetch<BlockedService>(
        `/myconext/api/idp/service/blocked/${encodeURIComponent(id)}`,
    );
export const useBlockedService = (id: string) =>
    useQuery({
        queryKey: ['blockedService', id],
        queryFn: () => fetchBlockedService(id),
        enabled: id !== '',
        retry: false,
    });

// Login methods
export const fetchLoginMethods = async (email: string): Promise<string[]> =>
    apiFetch<string[]>('/myconext/api/idp/service/email', {
        method: 'POST',
        body: { email },
    });

// Only the MFA-capable login methods
export const fetchMfaMethods = async (email: string): Promise<string[]> =>
    apiFetch<string[]>('/myconext/api/idp/service/email?filterMfa=true', {
        method: 'POST',
        body: { email },
    });

// The redirect from the server only carries the hash, so the email is resolved from it.
export const fetchMfaMethodsByHash = async (
    hash: string,
): Promise<string[]> => {
    const { email } = await fetchUserInfoByHash(hash);
    if (!email) {
        throw new Error('No email found for hash');
    }
    return fetchMfaMethods(email);
};

export const useMfaMethodsByHash = (hash: string) =>
    useQuery({
        queryKey: ['mfaMethodsByHash', hash],
        queryFn: () => fetchMfaMethodsByHash(hash),
        enabled: hash !== '',
        retry: false,
    });
