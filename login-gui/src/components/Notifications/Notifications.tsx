import { useEffect } from 'react';

import { sanitizeHtml } from '@myconext/shared-gui';
import {
    InfoIcon,
    WarningCircleIcon,
    WarningIcon,
} from '@phosphor-icons/react';
import {
    Alert,
    AlertAction,
    AlertDescription,
    Button,
} from '@surfnet/curve-react';

import type { NotificationType } from '../../api/notifications.ts';
import I18n from '../../locale/I18n';
import {
    dismissNotification,
    loadNotifications,
    useNotificationsStore,
} from '../../store/notifications';
import styles from './Notifications.module.scss';

const variants = {
    INFO: { variant: 'info', icon: <InfoIcon /> },
    WARNING: { variant: 'warning', icon: <WarningIcon /> },
    DANGER: { variant: 'danger', icon: <WarningCircleIcon /> },
} as const satisfies Record<NotificationType, unknown>;

export function Notifications() {
    const notifications = useNotificationsStore((state) => state.notifications);

    useEffect(() => {
        void loadNotifications();
    }, []);

    if (notifications.length === 0) {
        return null;
    }

    return (
        <div className={styles.notifications}>
            <div className={styles.list}>
                {notifications.map(({ id, text, format, notificationType }) => {
                    const { variant, icon } =
                        variants[notificationType] ?? variants.INFO;
                    return (
                        <Alert
                            key={id}
                            variant={variant}
                            className={styles.alert}
                        >
                            {icon}
                            {format === 'html' ? (
                                <AlertDescription
                                    dangerouslySetInnerHTML={{
                                        __html: sanitizeHtml(text),
                                    }}
                                />
                            ) : (
                                <AlertDescription>{text}</AlertDescription>
                            )}
                            <AlertAction>
                                <Button
                                    variant="outline"
                                    size="sm"
                                    onClick={() => dismissNotification(id)}
                                >
                                    {I18n.t('notifications.gotIt')}
                                </Button>
                            </AlertAction>
                        </Alert>
                    );
                })}
            </div>
        </div>
    );
}
