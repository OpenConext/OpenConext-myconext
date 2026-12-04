import { useSearchParams } from 'react-router';

import {
    CheckCircleIcon,
    EnvelopeSimpleIcon,
    WarningIcon,
} from '@phosphor-icons/react';
import {
    Button,
    Empty,
    EmptyContent,
    EmptyDescription,
    EmptyHeader,
    EmptyMedia,
    EmptyTitle,
} from '@surfnet/curve-react';
import { useMutation } from '@tanstack/react-query';

import { confirmServiceDeskEmail } from '../../api';
import { GuestLayout } from '../../components/GuestLayout';
import I18n from '../../locale/I18n';

// the page of the link in the mail for an email change by the service desk, it
// needs no login as the user may not have access to the old address
export default function ConfirmEmail() {
    const [searchParams] = useSearchParams();
    const hash = searchParams.get('h') ?? '';
    // only a click confirms, so a mail scanner that opens the link changes nothing
    const { mutate, data, error, isPending } = useMutation({
        mutationFn: confirmServiceDeskEmail,
    });

    const failed = !hash || !!error;
    const taken = error instanceof Response && error.status === 409;
    const state = data ? 'done' : failed ? 'failed' : 'confirm';
    const Icon = {
        done: CheckCircleIcon,
        failed: WarningIcon,
        confirm: EnvelopeSimpleIcon,
    }[state];

    return (
        <GuestLayout>
            <Empty>
                <EmptyHeader>
                    <EmptyMedia variant="icon">
                        <Icon />
                    </EmptyMedia>
                    <EmptyTitle>
                        {I18n.t(`confirmEmail.${state}.title`)}
                    </EmptyTitle>
                    <EmptyDescription>
                        {I18n.t(
                            taken
                                ? 'confirmEmail.failed.taken'
                                : `confirmEmail.${state}.info`,
                            { email: data?.email },
                        )}
                    </EmptyDescription>
                </EmptyHeader>
                <EmptyContent>
                    {state === 'confirm' && (
                        <Button
                            disabled={isPending}
                            onClick={() => mutate(hash)}
                        >
                            {I18n.t('confirmEmail.confirm.button')}
                        </Button>
                    )}
                    {state === 'done' && (
                        <Button onClick={() => window.location.assign('/')}>
                            {I18n.t('confirmEmail.done.button')}
                        </Button>
                    )}
                </EmptyContent>
            </Empty>
        </GuestLayout>
    );
}
