import { type ComponentProps, useState } from 'react';

import { OtpInput } from '@myconext/shared-gui';
import { ArrowLeftIcon } from '@phosphor-icons/react';
import { Button, Separator, Switch } from '@surfnet/curve-react';

import type { ServiceDeskUserDetail } from '../api';
import I18n from '../locale/I18n';
import '../pages/IdentityCheck.scss';
import '../tabs/Control.scss';

const DOCUMENT_ID_LENGTH = 6;

const formatDayOfBirth = (value: number) =>
    new Intl.DateTimeFormat(I18n.locale === 'nl' ? 'nl-NL' : 'en-GB', {
        day: 'numeric',
        month: 'long',
        year: 'numeric',
        timeZone: 'UTC',
    }).format(new Date(value));

// the names of the account at the institution, or else the names of the eduID
const identityChecks = (
    user: ServiceDeskUserDetail,
): { label: string; value?: string }[] => [
    { label: I18n.t('documentCheck.photo') },
    { label: I18n.t('documentCheck.valid') },
    {
        label: I18n.t('documentCheck.familyName'),
        value: user.institutionFamilyName ?? user.familyName ?? '',
    },
    {
        label: I18n.t('documentCheck.givenName'),
        value: user.institutionGivenName ?? user.givenName ?? '',
    },
    // not every eduID has a date of birth
    ...(user.dateOfBirth
        ? [
              {
                  label: I18n.t('documentCheck.dateOfBirth'),
                  value: formatDayOfBirth(user.dateOfBirth),
              },
          ]
        : []),
];

type IdentityDocumentCheckProps = {
    user: ServiceDeskUserDetail;
    confirmLabel: string;
    confirmVariant?: ComponentProps<typeof Button>['variant'];
    back: () => void;
    // the last characters of the document, once all checks are done
    onConfirm: (documentId: string) => void;
};

// the check of the identity document before the service desk changes an eduID
export const IdentityDocumentCheck = ({
    user,
    confirmLabel,
    confirmVariant,
    back,
    onConfirm,
}: IdentityDocumentCheckProps) => {
    const checks = identityChecks(user);
    const [checked, setChecked] = useState<boolean[]>(checks.map(() => false));
    const [documentId, setDocumentId] = useState('');
    const complete =
        checked.every(Boolean) && documentId.length === DOCUMENT_ID_LENGTH;

    return (
        <div className="control">
            <section className="control__section">
                <div className="control__intro">
                    <h2>{I18n.t('control.info')}</h2>
                    <p>{I18n.t('control.validDocuments')}</p>
                </div>
                <div className="control__checks">
                    {checks.map(({ label, value }, index) => (
                        <label key={label} className="control__check">
                            <Switch
                                checked={checked[index]}
                                onCheckedChange={(value) =>
                                    setChecked((current) =>
                                        current.map((item, i) =>
                                            i === index ? value : item,
                                        ),
                                    )
                                }
                            />
                            <span>
                                {label} <span>{value}</span>
                            </span>
                        </label>
                    ))}
                </div>
            </section>

            <section className="control__section">
                <h2>{I18n.t('documentCheck.documentId')}</h2>
                <OtpInput
                    length={DOCUMENT_ID_LENGTH}
                    pattern="^[a-zA-Z0-9]*$"
                    autoFocus={false}
                    align="start"
                    ariaLabel={I18n.t('documentCheck.documentId')}
                    value={documentId}
                    onChange={setDocumentId}
                    onComplete={setDocumentId}
                />
            </section>

            <Separator />

            <div className="control__actions control__actions--between">
                <Button
                    variant="outline"
                    size="lg"
                    className="identity-check__button"
                    onClick={back}
                >
                    <ArrowLeftIcon />
                    {I18n.t('documentCheck.back')}
                </Button>
                <Button
                    variant={confirmVariant}
                    size="lg"
                    className="identity-check__button"
                    disabled={!complete}
                    onClick={() => onConfirm(documentId)}
                >
                    {confirmLabel}
                </Button>
            </div>
        </div>
    );
};
