import I18n from "../locale/I18n";
import "./Footer.scss"
import {LanguageSelector} from "./LanguageSelector";
import {Link} from "react-router";
import surfLogo from "../assets/surf_logo.svg";
import eu_logo from "../assets/eu_logo.png";

export const Footer = () => {

    return (
        <footer className="footer">
            <div className="footer-page">
                <div className="footer-inner">
                    <div className="branding mobile">
                        <img src={eu_logo} className="eu-logo mobile" alt={I18n.t("footer.euLogoAlt")}/>
                    </div>
                    <nav className="menu">
                        <ul>
                            <li>
                                <Link to={"/terms"}>
                                    <span>{I18n.t("footer.terms")}</span>
                                </Link>
                            </li>
                            <li>
                                <Link to={"/privacy"}>
                                    <span>{I18n.t("footer.privacy")}</span>
                                </Link>
                            </li>
                        </ul>
                    </nav>
                    <LanguageSelector/>
                    <div className="branding">
                        <a href={I18n.t("footer.surfLink")} target="_blank"
                           rel="noopener noreferrer"
                           aria-label={I18n.t("footer.surfLogoLabel")}>
                            <img src={surfLogo} className="surf-logo" alt=""/>
                        </a>
                        <img src={eu_logo} className="eu-logo" alt={I18n.t("footer.euLogoAlt")}/>
                    </div>
                </div>
            </div>
        </footer>
    );
}
