import type { ReactNode } from 'react';
import { useNavigate } from 'react-router-dom';

import {
    ArrowClockwiseIcon,
    IdentificationCardIcon,
} from '@phosphor-icons/react';
import { Button } from '@surfnet/curve-react';

import I18n from '../locale/I18n';
import { useAppStore } from '../stores/AppStore';
import './CheckResult.scss';

type CheckResultProps = {
    header: string;
    info: string;
    restart: () => void;
    hideViewUser?: boolean;
    children?: ReactNode;
};

// the outcome of an identity check
export const CheckResult = ({
    header,
    info,
    restart,
    hideViewUser = false,
    children,
}: CheckResultProps) => {
    const navigate = useNavigate();
    const userId = useAppStore((state) => state.controlCode.userId);

    return (
        <section className="check-result">
            <div className="check-result__text">
                <h2>{header}</h2>
                <p>{info}</p>
            </div>
            {children}
            <div className="check-result__actions">
                {!hideViewUser && (
                    <Button
                        variant="outline"
                        size="lg"
                        className="identity-check__button"
                        disabled={!userId}
                        onClick={() => navigate(`/users/${userId}`)}
                    >
                        <IdentificationCardIcon />
                        {I18n.t('confirmation.viewEduId')}
                    </Button>
                )}
                <Button
                    variant="outline"
                    size="lg"
                    className="identity-check__button"
                    onClick={restart}
                >
                    <ArrowClockwiseIcon />
                    {I18n.t('confirmation.restart')}
                </Button>
            </div>
        </section>
    );
};
