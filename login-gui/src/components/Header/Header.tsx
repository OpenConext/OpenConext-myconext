import { useState } from 'react';

import { OverridableComponent } from '@myconext/shared-gui';
import {
    CaretDownIcon,
    GlobeIcon,
    MoonIcon,
    SunIcon,
} from '@phosphor-icons/react';
import {
    Button,
    DropdownMenu,
    DropdownMenuContent,
    DropdownMenuRadioGroup,
    DropdownMenuRadioItem,
    DropdownMenuTrigger,
} from '@surfnet/curve-react';
import { useQuery } from '@tanstack/react-query';

import { configQueryOptions } from '../../api';
import logo from '../../assets/logo-surf.svg';
import I18n, { AVAILABLE_LANGUAGES, switchLocale } from '../../locale/I18n';
import { useAppStore } from '../../store/store';
import styles from './Header.module.scss';

type Language = (typeof AVAILABLE_LANGUAGES)[number];

const isLanguage = (value: unknown): value is Language =>
    AVAILABLE_LANGUAGES.some((lang) => lang === value);

export const Header = () => {
    const [language, setLanguage] = useState<Language>(I18n.locale);
    const dark = useAppStore((state) => state.dark);
    const toggleDark = useAppStore((state) => state.toggleDark);
    const { data: config } = useQuery(configQueryOptions);
    const languages = AVAILABLE_LANGUAGES.filter((lang) =>
        (config?.supportedLanguages ?? '').split(',').includes(lang),
    );

    const handleLanguageChange = (updatedLanguage: string) => {
        if (isLanguage(updatedLanguage)) {
            setLanguage(updatedLanguage);
            switchLocale(updatedLanguage);
        }
    };

    return (
        <header className={styles.header} data-testid="app-header">
            <div className={styles.language} data-testid="language-selector">
                <Button
                    aria-label={I18n.t(
                        dark ? 'theme.lightMode' : 'theme.darkMode',
                    )}
                    className={styles.button}
                    data-testid="dark-mode-toggle"
                    onClick={toggleDark}
                >
                    {dark ? <SunIcon aria-hidden /> : <MoonIcon aria-hidden />}
                </Button>
                <DropdownMenu>
                    <DropdownMenuTrigger
                        render={
                            <Button
                                aria-label="Language"
                                className={styles.button}
                                data-testid="dropdown-trigger"
                            >
                                <GlobeIcon
                                    aria-hidden
                                    data-icon="inline-start"
                                />
                                {language.toUpperCase()}
                                <CaretDownIcon
                                    aria-hidden
                                    data-icon="inline-end"
                                />
                            </Button>
                        }
                    />
                    <DropdownMenuContent
                        align="end"
                        data-testid="dropdown-content"
                    >
                        <DropdownMenuRadioGroup
                            value={language}
                            data-testid="languages"
                            onValueChange={(value) =>
                                handleLanguageChange(value)
                            }
                        >
                            {languages.map((lang) => (
                                <DropdownMenuRadioItem
                                    key={lang}
                                    value={lang}
                                    data-testid={`language-${lang}`}
                                >
                                    {lang.toUpperCase()}
                                </DropdownMenuRadioItem>
                            ))}
                        </DropdownMenuRadioGroup>
                    </DropdownMenuContent>
                </DropdownMenu>
            </div>

            <div className={styles.logo} data-testid="logo">
                <OverridableComponent appCustomizationReactNodeKey="appLogo">
                    <img src={logo} alt="SURF" />
                </OverridableComponent>
            </div>
        </header>
    );
};
