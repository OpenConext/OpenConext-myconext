import pageNotFound from '../../assets/undraw_page_not_found.svg';
import { LoginContainer } from '../../components';
import I18n from '../../locale/I18n';
import styles from './route.module.scss';

export default function NotFound() {
    return (
        <LoginContainer title={I18n.t('notFound.title')}>
            <img
                className={styles.image}
                src={pageNotFound}
                alt={I18n.t('notFound.imageAlt')}
            />
        </LoginContainer>
    );
}
