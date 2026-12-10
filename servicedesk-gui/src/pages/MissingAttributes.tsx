import { useNavigate } from 'react-router-dom';

import { Button } from '@surfnet/curve-react';

import WarningLogo from '../icons/undraw_warning_qn4r.svg';
import I18n, { tHtml } from '../locale/I18n';
import './Forbidden.scss';

// The server redirects here when the identity provider does not release all required attributes
const MissingAttributes = () => {
    const navigate = useNavigate();

    return (
        <div className="forbidden-container">
            <div className="forbidden">
                <h1>{I18n.t('missingAttributes.title')}</h1>
                <p>{I18n.t('missingAttributes.info')}</p>
                <p
                    dangerouslySetInnerHTML={{
                        __html: tHtml('missingAttributes.contact'),
                    }}
                />
                <WarningLogo />
                <div className="actions">
                    <Button onClick={() => void navigate('/login')}>
                        {I18n.t('missingAttributes.back')}
                    </Button>
                </div>
            </div>
        </div>
    );
};

export default MissingAttributes;
