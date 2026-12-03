import { WarningIcon } from '@phosphor-icons/react';
import {
    AlertDialog,
    AlertDialogAction,
    AlertDialogCancel,
    AlertDialogContent,
    AlertDialogDescription,
    AlertDialogFooter,
    AlertDialogHeader,
    AlertDialogMedia,
    AlertDialogTitle,
} from '@surfnet/curve-react';

import I18n from '../locale/I18n';
import './BlockUserDialog.scss';

type RejectIdentityDialogProps = {
    name: string;
    onConfirm: () => void;
    onClose: () => void;
};

// mounted only while open
export const RejectIdentityDialog = ({
    name,
    onConfirm,
    onClose,
}: RejectIdentityDialogProps) => (
    <AlertDialog open onOpenChange={(open) => !open && onClose()}>
        <AlertDialogContent className="block-user">
            <AlertDialogHeader className="block-user__header">
                <AlertDialogMedia className="block-user__media">
                    <WarningIcon />
                </AlertDialogMedia>
                <div className="block-user__text">
                    <div className="block-user__intro">
                        <AlertDialogTitle>
                            {I18n.t('rejectIdentity.title')}
                        </AlertDialogTitle>
                        <AlertDialogDescription>
                            {I18n.t('rejectIdentity.question', { name })}
                        </AlertDialogDescription>
                        <ul>
                            {[
                                'code',
                                'unverified',
                                'retry',
                                'notice',
                                'activity',
                            ].map((key) => (
                                <li key={key}>
                                    {I18n.t(`rejectIdentity.info.${key}`)}
                                </li>
                            ))}
                        </ul>
                    </div>
                </div>
            </AlertDialogHeader>
            <AlertDialogFooter>
                <AlertDialogCancel>
                    {I18n.t('rejectIdentity.cancel')}
                </AlertDialogCancel>
                <AlertDialogAction variant="destructive" onClick={onConfirm}>
                    {I18n.t('rejectIdentity.confirm')}
                </AlertDialogAction>
            </AlertDialogFooter>
        </AlertDialogContent>
    </AlertDialog>
);
