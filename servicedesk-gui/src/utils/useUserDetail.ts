import { useEffect, useState } from 'react';

import { type ServiceDeskUserDetail, getUserDetail } from '../api';

export const useUserDetail = (id: string) => {
    const [user, setUser] = useState<ServiceDeskUserDetail | null>(null);
    const [failed, setFailed] = useState(false);

    useEffect(() => {
        const load = async () => {
            try {
                setUser(await getUserDetail(id));
            } catch {
                setFailed(true);
            }
        };
        void load();
    }, [id]);

    return { user, failed };
};
