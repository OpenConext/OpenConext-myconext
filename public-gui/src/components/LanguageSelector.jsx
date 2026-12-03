import I18n, {AVAILABLE_LANGUAGES} from "../locale/I18n";
import {useAppStore} from "../stores/AppStore.js";
import Cookies from "js-cookie";
import {replaceQueryParameter} from "../utils/QueryParameters";
import {stopEvent} from "../utils/Utils";
import "./LanguageSelector.scss"

export const LanguageSelector = () => {

    const handleChooseLocale = locale => e => {
        stopEvent(e);
        Cookies.set("lang", locale, {
            expires: 365,
            secure: document.location.protocol.endsWith("https"),
            domain: window.location.hostname.split(".").slice(-2).join(".")
        });
        I18n.locale = locale;

        const path = window.location.pathname;

        if (path === "/servicedesk-en") {
            window.location.href = "/servicedesk";
        } else if (path === "/servicedesk") {
            window.location.href = "/servicedesk-en";
        } else {
            window.location.search = replaceQueryParameter(window.location.search, "lang", locale);
        }

    };

    const renderLocaleChooser = locale => {
        return (
            <a href={"locale"} className={`${I18n.locale === locale ? "is-active" : ""}`}
               title={I18n.t("select_locale")}
               onClick={handleChooseLocale(locale)}>
                {I18n.translations[locale].code}
            </a>
        );
    }

    const supportedLanguages = useAppStore(state => state.config.supportedLanguages);
    const languages = AVAILABLE_LANGUAGES.filter(lang => (supportedLanguages ?? "").split(",").includes(lang));

    return (
        <nav className="sds--language-switcher sds--text--body--small" aria-label="Language">
            <ul>
                {languages.map((lang, index) =>
                    <li key={lang}>
                        {renderLocaleChooser(lang)}
                        {index < languages.length - 1 &&
                            <span className="sds--language-sds--divider">|</span>}
                    </li>
                )}
            </ul>
        </nav>
    );
}
