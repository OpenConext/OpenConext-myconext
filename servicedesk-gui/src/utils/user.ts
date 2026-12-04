import type { ServiceDeskUserDetail } from '../api';

export const userName = (user: ServiceDeskUserDetail | null) =>
    [user?.chosenName || user?.givenName, user?.familyName]
        .filter(Boolean)
        .join(' ');
