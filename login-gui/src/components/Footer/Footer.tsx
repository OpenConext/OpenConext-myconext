import logo from '../../assets/logo-surf.svg';
import I18n from '../../locale/I18n';
import styles from './Footer.module.scss';

type FooterLink = { label: string; href: string };

export const Footer = () => {
    const links: FooterLink[] = [
        { label: I18n.t('footer.terms'), href: I18n.t('footer.termsUrl') },
        { label: I18n.t('footer.privacy'), href: I18n.t('footer.privacyUrl') },
        { label: I18n.t('footer.about'), href: I18n.t('footer.aboutUrl') },
    ];

    return (
        <footer className={styles.footer}>
            <div className={styles.container}>
                <nav
                    className={styles.links}
                    aria-label={I18n.t('footer.navLabel')}
                >
                    {links.map(({ label, href }) => (
                        <a
                            key={label}
                            href={href}
                            className={styles.link}
                            target="_blank"
                            rel="noreferrer"
                        >
                            {label}
                        </a>
                    ))}
                </nav>
                <img
                    src={logo}
                    alt={I18n.t('footer.logoAlt')}
                    className={styles.logo}
                    width={70.9}
                    height={36}
                />
            </div>
        </footer>
    );
};
