import { ProhibitIcon } from '@phosphor-icons/react';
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
    FieldError,
} from '@surfnet/curve-react';

import I18n from '../locale/I18n';
import { useAppStore } from '../stores/AppStore';
import './BlockUserDialog.scss';

const MY_EDUID_URL = 'https://mijn.eduid.nl';

type ResetMfaDialogProps = {
    isPending: boolean;
    isError: boolean;
    onConfirm: () => void;
    onClose: () => void;
};

// mounted only while open
export const ResetMfaDialog = ({
    isPending,
    isError,
    onConfirm,
    onClose,
}: ResetMfaDialogProps) => {
    const myEduIdUrl =
        useAppStore((state) => state.config.myconextBaseUrl) ?? MY_EDUID_URL;

    return (
        <AlertDialog open onOpenChange={(open) => !open && onClose()}>
            <AlertDialogContent className="block-user">
                <AlertDialogHeader className="block-user__header">
                    <AlertDialogMedia className="block-user__media">
                        <ProhibitIcon />
                    </AlertDialogMedia>
                    <div className="block-user__text">
                        <div className="block-user__intro">
                            <AlertDialogTitle>
                                {I18n.t('resetMfa.dialog.title')}
                            </AlertDialogTitle>
                            <AlertDialogDescription>
                                {I18n.t('resetMfa.dialog.explanation')}{' '}
                                <a
                                    href={myEduIdUrl}
                                    target="_blank"
                                    rel="noreferrer"
                                >
                                    {new URL(myEduIdUrl).host}
                                </a>
                            </AlertDialogDescription>
                        </div>
                        {isError && (
                            <FieldError>{I18n.t('resetMfa.error')}</FieldError>
                        )}
                    </div>
                </AlertDialogHeader>
                <AlertDialogFooter>
                    <AlertDialogCancel>
                        {I18n.t('resetMfa.dialog.cancel')}
                    </AlertDialogCancel>
                    <AlertDialogAction
                        variant="destructive"
                        disabled={isPending}
                        onClick={onConfirm}
                    >
                        {I18n.t('resetMfa.confirm')}
                    </AlertDialogAction>
                </AlertDialogFooter>
            </AlertDialogContent>
        </AlertDialog>
    );
};
