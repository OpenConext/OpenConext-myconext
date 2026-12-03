import { CheckResult } from '../components/CheckResult';
import HighFive from '../icons/undraw_High_five.svg';
import I18n from '../locale/I18n';
import './Confirmation.scss';

const Confirmation = ({ restart }: { restart: () => void }) => (
    <CheckResult
        header={I18n.t('confirmation.header')}
        info={I18n.t('confirmation.info')}
        restart={restart}
    >
        <div className="confirmation__image">
            <HighFive />
        </div>
    </CheckResult>
);

export default Confirmation;
