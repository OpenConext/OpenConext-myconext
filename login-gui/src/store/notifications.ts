import Cookies from 'js-cookie';
import { create } from 'zustand';

import { fetchNotifications } from '../api/notifications.ts';
import type { Notification } from '../api/notifications.ts';

// the dismissed ids are remembered for a year
const COOKIE_NAME = 'dismissed-notifications';

type NotificationsStoreState = {
    notifications: Notification[];
};

const readDismissed = (): number[] => {
    try {
        const parsed: unknown = JSON.parse(Cookies.get(COOKIE_NAME) ?? '[]');
        return Array.isArray(parsed)
            ? parsed.filter((id): id is number => typeof id === 'number')
            : [];
    } catch {
        return [];
    }
};

export const useNotificationsStore = create<NotificationsStoreState>()(() => ({
    notifications: [],
}));

let pending: Promise<void> | undefined;

// fetches the notifications once, without the ones the user has already dismissed
export const loadNotifications = () => {
    pending ??= refreshNotifications();
    return pending;
};

export const refreshNotifications = async () => {
    try {
        const dismissed = readDismissed();
        const notifications = await fetchNotifications();
        useNotificationsStore.setState({
            notifications: notifications.filter(
                ({ id }) => !dismissed.includes(id),
            ),
        });
    } catch {
        // notifications are optional, a failure must not block the page
        pending = undefined;
    }
};

// hides the notification and remembers its id in a cookie
export const dismissNotification = (id: number) => {
    const dismissed = readDismissed();
    if (!dismissed.includes(id)) {
        Cookies.set(COOKIE_NAME, JSON.stringify([...dismissed, id]), {
            expires: 365,
            secure: document.location.protocol === 'https:',
            sameSite: 'lax',
        });
    }
    useNotificationsStore.setState((state) => ({
        notifications: state.notifications.filter((n) => n.id !== id),
    }));
};
