import { useState } from 'react';
import type { ComponentProps } from 'react';

import { EyeIcon, EyeSlashIcon } from '@phosphor-icons/react';
import {
    InputGroup,
    InputGroupAddon,
    InputGroupButton,
    InputGroupInput,
} from '@surfnet/curve-react';

import I18n from '../locale/I18n';

type PasswordInputProps = Omit<ComponentProps<'input'>, 'type'>;

// a password input with a button to show the password in plain text
export const PasswordInput = (props: PasswordInputProps) => {
    const [visible, setVisible] = useState(false);
    const label = I18n.t(
        visible
            ? 'security.password.flow.hidePassword'
            : 'security.password.flow.showPassword',
    );
    return (
        <InputGroup>
            <InputGroupInput
                {...props}
                type={visible ? 'text' : 'password'}
                // a visible password must not be corrected or capitalized
                autoCapitalize="off"
                autoCorrect="off"
                spellCheck={false}
            />
            <InputGroupAddon align="inline-end">
                <InputGroupButton
                    size="icon-xs"
                    aria-label={label}
                    aria-controls={props.id}
                    title={label}
                    onClick={() => setVisible((shown) => !shown)}
                >
                    {visible ? (
                        <EyeSlashIcon aria-hidden />
                    ) : (
                        <EyeIcon aria-hidden />
                    )}
                </InputGroupButton>
            </InputGroupAddon>
        </InputGroup>
    );
};
