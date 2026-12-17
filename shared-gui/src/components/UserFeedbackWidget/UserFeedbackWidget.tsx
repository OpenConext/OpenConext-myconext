import { useCallback, useRef, useState } from 'react';
import { useLocation } from 'react-router';

import html2canvas from 'html2canvas-pro';
import { toast } from 'sonner';

import {
    Button,
    Checkbox,
    Dialog,
    DialogContent,
    DialogFooter,
    DialogHeader,
    DialogTitle,
    Label,
    Textarea,
} from '@surfnet/curve-react';
import { useMutation } from '@tanstack/react-query';

import { escapeHtml } from '../../utils/escapeHtml';
import { sanitizeHtml } from '../../utils/sanitizeHtml';
import './UserFeedbackWidget.scss';

export type FeedbackPayload = {
    message: string;
    url: string;
    includeScreenshot: boolean;
    screenshotBase64?: string;
    screenshotContentType?: string;
};

export type FeedbackUser = { chosenName?: string; email?: string };

export type FeedbackConfig = {
    supportEmail?: string;
    feedbackFromEmail?: string;
};

export type UserFeedbackWidgetProps = {
    user?: FeedbackUser;
    config?: FeedbackConfig;
    // the translations of the `feedback.*` keys stay with the app
    t: (key: string, options?: Record<string, string>) => string;
    locale: string;
    sendFeedback: (payload: FeedbackPayload) => Promise<unknown>;
};

const MAX_SCREENSHOT_BYTES = 5 * 1024 * 1024;

export const UserFeedbackWidget = ({
    user,
    config,
    t,
    locale,
    sendFeedback,
}: UserFeedbackWidgetProps) => {
    const location = useLocation();
    const [open, setOpen] = useState(false);
    const [message, setMessage] = useState('');
    const [includeScreenshot, setIncludeScreenshot] = useState(true);
    const [previewScreenshot, setPreviewScreenshot] = useState<string | null>(
        null,
    );
    const inputRef = useRef<HTMLTextAreaElement>(null);

    const closeModal = () => {
        setOpen(false);
        setMessage('');
        setIncludeScreenshot(true);
        setPreviewScreenshot(null);
        document.body.classList.remove('feedback-open');
    };

    const { mutate, isPending } = useMutation({
        mutationFn: sendFeedback,
        onSuccess: () => {
            closeModal();
            toast.success(t('feedback.flash'));
        },
    });

    const captureScreenshot = useCallback(async () => {
        window.scrollTo({ top: 0, behavior: 'instant' });
        document.body.classList.add('feedback-capture');
        try {
            const canvas = await html2canvas(document.body, {
                backgroundColor: null,
                useCORS: true,
                scale: 1,
                windowWidth: document.body.clientWidth,
                windowHeight: document.body.scrollHeight,
            });
            return canvas.toDataURL('image/png');
        } finally {
            document.body.classList.remove('feedback-capture');
        }
    }, []);

    const handleOpen = useCallback(async () => {
        // capture the page before the feedback dialog is in the DOM, so any
        // other open dialog ends up in the screenshot
        const dataUrl = await captureScreenshot();
        document.body.classList.add('feedback-open');
        setOpen(true);
        setPreviewScreenshot(dataUrl);
        setTimeout(() => inputRef.current?.focus(), 25);
    }, [captureScreenshot]);

    const handleSubmit = () => {
        if (!message.trim()) {
            return;
        }
        const payload: FeedbackPayload = {
            message,
            url: `${window.location.origin}${location.pathname}${location.search}${location.hash}`,
            includeScreenshot,
        };
        if (includeScreenshot && previewScreenshot) {
            const base64 = previewScreenshot.split(',')[1] || '';
            const estimatedBytes = Math.ceil((base64.length * 3) / 4);
            if (estimatedBytes > MAX_SCREENSHOT_BYTES) {
                toast.error(t('feedback.tooLarge'));
            } else if (base64.length > 0) {
                payload.screenshotBase64 = base64;
                payload.screenshotContentType = 'image/png';
            }
        }
        mutate(payload);
    };

    const renderMailPreview = () => {
        const dateStr = new Date().toLocaleDateString(locale, {
            weekday: 'short',
            year: 'numeric',
            month: 'short',
            day: 'numeric',
            hour: '2-digit',
            minute: '2-digit',
        });

        return (
            <div className="mail-preview">
                <div className="mail-preview__toolbar">
                    <div className="mail-preview__dots">
                        <span className="dot red" />
                        <span className="dot yellow" />
                        <span className="dot green" />
                    </div>
                    <span
                        id="feedback-preview-title"
                        className="mail-preview__toolbar-title"
                    >
                        {t('feedback.preview.subjectLineInfo')}
                    </span>
                </div>
                <div className="mail-preview__header">
                    <div className="mail-preview__field">
                        <span className="lefty">
                            {t('feedback.preview.to')}:
                        </span>
                        <span className="value">{config?.supportEmail}</span>
                    </div>
                    <div className="mail-preview__field">
                        <span className="lefty">
                            {t('feedback.preview.from')}:
                        </span>
                        <span className="value">
                            {config?.feedbackFromEmail}
                        </span>
                    </div>
                    <div className="mail-preview__field">
                        <span className="lefty">
                            {t('feedback.preview.subject')}:
                        </span>
                        <span className="value">
                            {t('feedback.preview.subjectLine')}
                        </span>
                    </div>
                    <div className="mail-preview__field">
                        <span className="lefty">
                            {t('feedback.preview.date')}:
                        </span>
                        <span className="value">{dateStr}</span>
                    </div>
                </div>
                {/* focusable, so that the keyboard can scroll it */}
                <div
                    className="mail-preview__body"
                    role="region"
                    aria-labelledby="feedback-preview-title"
                    tabIndex={0}
                >
                    <p className="greeting">{t('feedback.preview.greeting')}</p>
                    <p className="intro">
                        {t('feedback.preview.providedFeedback', {
                            name: user?.chosenName || '',
                        })}
                    </p>
                    <div className="mail-preview__quote">
                        <p className={message.trim() ? '' : 'placeholder'}>
                            {message.trim() ||
                                t('feedback.preview.messagePlaceholder')}
                        </p>
                    </div>
                    {includeScreenshot && previewScreenshot && (
                        <div className="mail-preview__screenshot">
                            <img
                                src={previewScreenshot}
                                alt={t('feedback.preview.screenshotLabel')}
                            />
                        </div>
                    )}
                    {includeScreenshot && !previewScreenshot && (
                        <div className="mail-preview__screenshot-loading" />
                    )}
                    <p className="follow-up">
                        {t('feedback.preview.followUp', {
                            email: user?.email || '',
                        })}
                    </p>
                </div>
            </div>
        );
    };

    return (
        <>
            {open ? (
                <Dialog open onOpenChange={(next) => !next && closeModal()}>
                    <DialogContent className="feedback-preview-dialog">
                        <DialogHeader>
                            <DialogTitle>{t('feedback.title')}</DialogTitle>
                        </DialogHeader>
                        <div className="user-feedback-widget__layout">
                            <div className="user-feedback-widget__form">
                                <div className="user-feedback-widget__modal">
                                    <p id="feedback-info">
                                        {t('feedback.info')}
                                    </p>
                                    <Textarea
                                        name="feedback"
                                        id="feedback"
                                        aria-labelledby="feedback-info"
                                        value={message}
                                        rows={10}
                                        ref={inputRef}
                                        onChange={(e) =>
                                            setMessage(e.target.value)
                                        }
                                    />
                                    <Label className="user-feedback-widget__options">
                                        <Checkbox
                                            checked={includeScreenshot}
                                            onCheckedChange={() =>
                                                setIncludeScreenshot(
                                                    !includeScreenshot,
                                                )
                                            }
                                        />
                                        {t('feedback.includeScreenshot')}
                                    </Label>
                                    <section className="disclaimer">
                                        <span
                                            dangerouslySetInnerHTML={{
                                                __html: sanitizeHtml(
                                                    t('feedback.disclaimer'),
                                                ),
                                            }}
                                        />
                                    </section>
                                    <section className="help">
                                        <h3 className="title">
                                            {t('feedback.help')}
                                        </h3>
                                        <span
                                            dangerouslySetInnerHTML={{
                                                __html: sanitizeHtml(
                                                    t('feedback.helpInfo', {
                                                        email: escapeHtml(
                                                            config?.supportEmail,
                                                        ),
                                                    }),
                                                ),
                                            }}
                                        />
                                    </section>
                                </div>
                            </div>
                            {renderMailPreview()}
                        </div>
                        <DialogFooter>
                            <Button variant="outline" onClick={closeModal}>
                                {t('feedback.cancel')}
                            </Button>
                            <Button
                                disabled={isPending || !message.trim()}
                                onClick={handleSubmit}
                            >
                                {t('feedback.submit')}
                            </Button>
                        </DialogFooter>
                    </DialogContent>
                </Dialog>
            ) : (
                <div className="user-feedback-widget">
                    <button
                        className="user-feedback-widget__trigger"
                        onClick={handleOpen}
                        type="button"
                    >
                        {t('feedback.widgetLabel')}
                    </button>
                </div>
            )}
        </>
    );
};
