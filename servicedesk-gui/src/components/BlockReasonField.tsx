import { Field, FieldLabel, Input } from '@surfnet/curve-react';

import { MAX_BLOCK_REASON_LENGTH } from '../api';

type BlockReasonFieldProps = {
    id: string;
    label: string;
    value: string;
    onChange: (value: string) => void;
};

export const BlockReasonField = ({
    id,
    label,
    value,
    onChange,
}: BlockReasonFieldProps) => (
    <Field className="block-user__reason">
        <FieldLabel htmlFor={id}>{label}</FieldLabel>
        <Input
            id={id}
            value={value}
            maxLength={MAX_BLOCK_REASON_LENGTH}
            autoComplete="off"
            onChange={(event) => onChange(event.target.value)}
        />
    </Field>
);
