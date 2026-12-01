import { Field, FieldLabel, Textarea } from '@surfnet/curve-react';

import { MAX_BLOCK_REASON_LENGTH } from '../api';

type BlockReasonFieldProps = {
    id: string;
    label: string;
    placeholder?: string;
    optional?: boolean;
    value: string;
    onChange: (value: string) => void;
};

export const BlockReasonField = ({
    id,
    label,
    placeholder,
    optional,
    value,
    onChange,
}: BlockReasonFieldProps) => (
    <Field className="block-user__reason" optional={optional}>
        <FieldLabel htmlFor={id}>{label}</FieldLabel>
        <Textarea
            id={id}
            value={value}
            placeholder={placeholder}
            maxLength={MAX_BLOCK_REASON_LENGTH}
            rows={3}
            onChange={(event) => onChange(event.target.value)}
        />
    </Field>
);
