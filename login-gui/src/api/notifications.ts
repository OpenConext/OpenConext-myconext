import { apiFetch } from '../utils/apiFetch.ts';

export type NotificationType = 'INFO' | 'WARNING' | 'DANGER';

export type Notification = {
    id: number;
    // ISO-8601 instants
    startAt?: string;
    endsAt?: string;
    creator?: string;
    // html when format is "html"
    text: string;
    format?: string;
    notificationType: NotificationType;
};

// the server enum name of the eduID login client, the dashed form is not accepted
export const CLIENT_ID_EDUID_LOGIN = 'EDUID_LOGIN';

export const fetchNotifications = async (): Promise<Notification[]> =>
    apiFetch<Notification[]>(
        `/myconext/api/notifications/?clientId=${CLIENT_ID_EDUID_LOGIN}`,
    );
