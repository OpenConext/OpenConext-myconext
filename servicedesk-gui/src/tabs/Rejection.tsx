import { CheckResult } from '../components/CheckResult';
import I18n from '../locale/I18n';

type RejectionProps = { restart: () => void; userViewable: boolean };

const Rejection = ({ restart, userViewable }: RejectionProps) => (
    <CheckResult
        header={I18n.t('rejection.header')}
        info={I18n.t('rejection.info')}
        restart={restart}
        hideViewUser={!userViewable}
    />
);

export default Rejection;
