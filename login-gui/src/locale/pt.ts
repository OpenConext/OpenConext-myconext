import type { AppTranslation } from '@myconext/shared-gui';

const pt: AppTranslation = {
    globalVariables: {
        productName: 'myConext',
    },
    code: 'PT',
    languages: {
        language: 'Language',
        en: 'English',
        nl: 'Dutch',
        pt: 'Portuguese',
    },
    theme: {
        darkMode: 'Dark mode',
        lightMode: 'Light mode',
    },
    common: {
        loading: 'Loading...',
    },
    footer: {
        navLabel: 'Footer',
        terms: 'Terms of Use',
        termsUrl: 'https://eduid.nl/terms-of-use/',
        privacy: 'Privacy and terms',
        privacyUrl: 'https://eduid.nl/privacy-policy/',
        about: 'About eduID',
        aboutUrl: 'https://eduid.nl/about?lang=en',
        logoAlt: 'SURF',
    },
    landing: {
        title: 'What is eduID for?',
        description: 'Your ID for lifelong learning',
        services:
            "Log in to a growing number of education and research services, whether you're a student, staff member, or professional.",
        career: 'Your eduID stays with you throughout your entire career, from your studies to work and courses later in life.',
        control:
            'You always have full insight into and control over your personal data.',
        imageAlt: 'Phone',
        more: 'Learn more about eduID',
    },
    notFound: {
        title: 'Page not found',
        imageAlt: 'Page not found illustration',
    },
    login: {
        title: 'Log in with {{productName}}',
        email: 'Email address',
        accountNotFound:
            'We couldn’t find a {{productName}} account with this email address. Try another one.',
        descriptionWithService: 'to continue to {{serviceName}}',
        description: 'to continue',
        useOtherAccount: 'Use another account',
        submit: 'Continue',
        noAccount: "Don't have a {{productName}} yet?",
        createAccount: 'Create a {{productName}}',
    },
    request: {
        title: 'Create a {{productName}}',
        email: 'Email address',
        givenName: 'First name',
        familyName: 'Last name',
        submit: 'Continue',
        agree: 'I agree with <a target="_blank" rel="noopener noreferrer" href="https://eduid.nl/terms-of-use/">the terms of service</a> and I\'ve read <a target="_blank" rel="noopener noreferrer" href="https://eduid.nl/privacy">the privacy policy</a>.',
        hasAccount: 'Already have a {{productName}}?',
        login: 'Log in',
        emailInUse: 'This email address is already in use.',
        emailNotAllowed: 'This email address is not allowed.',
    },
    requestSuccess: {
        title: 'Your {{productName}} has been created',
        info: 'We have also sent you a confirmation email.',
        next: 'Next',
    },
    success: {
        title: 'Login almost done!',
        info: [
            'Please go back to the screen where you requested the link and follow the instructions there.',
            'You can close this tab / window.',
        ],
    },
    remember: {
        title: 'Stay signed in?',
        info: "You won't need to log in again next time. Only do this on a device you don't share with others.",
        yes: 'Yes, stay signed in',
        no: 'No, not needed',
        error: 'Something went wrong. Please try again.',
    },
    expired: {
        title: 'Your code is invalid',
        info: 'The code you used is either expired or has already been used.',
        back: 'Go to eduid.nl',
    },
    maxAttempts: {
        title: 'Maximum attempts reached',
        info: "You've reached the maximum verification attempts.",
        back: 'Go to eduid.nl',
    },
    blocked: {
        title: 'Access blocked',
        info: '{{institution}} has blocked your access to {{serviceName}} and the other services of {{institution}}.',
        infoNoInstitution:
            'The institution of {{serviceName}} has blocked your access to its services.',
        unknown:
            'Your access to this service has been blocked by the institution, or the login has expired.',
        active: 'Your eduID itself is still active, you can keep using it for the services of other institutions.',
        contact:
            'Do you have questions about this block? Please contact the service desk of {{institution}}.',
        contactNoInstitution:
            'Do you have questions about this block? Please contact the service desk of the institution.',
        back: 'Go to eduid.nl',
    },
    rateLimited: {
        title: 'Maximum attempts reached',
        info: "You've reached the maximum attempts and your account is suspended for 15 minutes.",
    },
    codeScreen: {
        sending: 'Sending code...',
        sendFailed: 'The code could not be sent. Please try again.',
        invalid: 'Invalid code, please try again.',
        title: 'Log in with {{productName}}',
        description: 'Enter the code sent to {{email}}',
        inputLabel: 'Code',
        submit: 'Continue',
        noEmail: "Didn't receive the email? Check your spam folder, or",
        resend: 'send a new code',
        noAccess: "Can't access your mail?",
        otherMethod: 'Use another login method',
    },
    password: {
        title: 'Log in with {{productName}}',
        descriptionWithService: 'to continue to {{serviceName}}',
        description: 'to continue',
        label: 'Password',
        submit: 'Continue',
        incorrect: 'Password is incorrect',
        error: 'Something went wrong. Please try again.',
        otherMethod: 'Use another login method',
    },
    webAuthn: {
        title: 'Log in with {{productName}}',
        descriptionWithService: 'to continue to {{serviceName}}',
        description: 'to continue',
        explanation:
            'Your device will open a new window. Follow the instructions there to log in.',
        submit: 'Log in with a passkey',
        error: "You can't use the passkey at this moment",
        otherMethod: 'Use another login method',
    },
    redirectMobileApp: {
        'account-linked': {
            title: 'Account linked!',
            info: 'Your institutional account has been linked, click the button below to open your new account in the eduID app.',
            infoDesktop:
                'Your institutional account has been linked, scan the code below to open your new account in the eduID app.',
        },
        'add-password': {
            title: 'New password requested!',
            info: 'To add your new password, click the button below to open eduID app.',
            infoDesktop:
                'To add your new password, scan the code below to open eduID app.',
        },
        created: {
            title: 'Account created!',
            info: 'Your account has been created, click the button below to open your new account in the eduID app.',
            infoDesktop:
                'Your account has been created, scan the code below to open your new account in the eduID app.',
        },
        'eppn-already-linked': {
            title: 'EPPN already linked!',
            info: 'Your account has not been linked, click the button below to open the eduID app.',
            infoDesktop:
                'Your account has not been linked, scan the code below to open the eduID app.',
        },
        'subject-already-linked': {
            title: 'Subject already linked!',
            info: 'Your account has not been verified, click the button below to open the eduID app.',
            infoDesktop:
                'Your account has not been verified, scan the code below to open the eduID app.',
        },
        expired: {
            title: 'Session expired!',
            info: 'Your account has not been linked, click the button below to open the eduID app.',
            infoDesktop:
                'Your account has not been linked, scan the code below to open the eduID app.',
        },
        fallback: {
            title: 'eduID app!',
            info: 'You have opened a link to the eduID app in the browser, click the button below to open eduID app.',
            infoDesktop:
                'You have opened a link to the eduID app in the browser, scan the code below to open eduID app.',
        },
        'reset-password': {
            title: 'Reset password requested!',
            info: 'To reset your password, click the button below to open eduID app.',
            infoDesktop:
                'To reset your password, scan the code below to open eduID app.',
        },
        security: {
            title: 'Security!',
            info: 'To view and update your security settings, click the button below to open eduID app.',
            infoDesktop:
                'To view and update your security settings, scan the code below to open eduID app.',
        },
        'update-email': {
            title: 'New email confirmed!',
            info: 'To finalize your email update, click the button below to open eduID app.',
            infoDesktop:
                'To finalize your email update, scan the code below to open eduID app.',
        },
        'external-account-linked': {
            title: 'External Account linked!',
            info: 'Your external account has been linked, click the button below to open your new account in the eduID app.',
            infoDesktop:
                'Your external account has been linked, scan the code below to open your new account in the eduID app.',
        },
        'external-account-linked-error': {
            title: 'External account error!',
            info: 'Your external account has not been verified, click the button below to open the eduID app.',
            infoDesktop:
                'Your external account has not been verified, scan the code below to open the eduID app.',
        },
        proceed: 'Go to eduID app',
        qr: 'Scan to go to eduID app',
    },
    webAuthnTest: {
        title: 'Test security key',
        explanation:
            'Click the button below to test a security key. Please follow the instructions given by your browser.',
        submit: 'Test',
        error: "You can't use the security key at this moment",
    },
    addWebAuthn: {
        title: 'Add security key',
        explanation:
            'Press the button below to add a security key to your eduID. Please follow the instructions given by your browser.',
        submit: 'Start',
        error: {
            generic: "The security key couldn't be added. Please try again.",
            keyAlreadyExist:
                'This device is already registered for this account. Try again with a different device, such as a YubiKey or another browser, or go back and register the eduID app as MFA.',
        },
    },
    useApp: {
        title: 'Check your {{productName}} app',
        description:
            "We've sent a push notification to your app to check that it's you logging in.",
        scanTitle: 'Scan the QR code with your {{productName}} app',
        qrAlt: 'QR code to log in with the {{productName}} app',
        openApp: 'Open the app on this device',
        noNotification: 'No notification?',
        createQr: 'Create a QR code',
        offline: 'Does your phone show a code?',
        enterCode: 'Enter code',
        codeLabel: 'Code from your app',
        codeIncorrect: 'The code is invalid.',
        suspended: 'The verification from your app failed.',
        suspendedWait:
            "You'll have to wait {{minutes}} {{unit}} before you can try again.",
        suspendedRetry: 'You can try again.',
        minute: 'minute',
        minutes: 'minutes',
        startError: 'Something went wrong. Please try again.',
        timeOutTitle: 'Session timed out',
        timeOutInfo: 'Your session timed out.',
        timeOutRetry: 'Try again',
        noAccess: "Can't access the app?",
        reRegister: 'Re-register the app',
        reRegisterUrl: 'https://eduid.nl/help',
        or: 'or',
        otherMethod: 'use another login method',
    },
    options: {
        title: 'Log in with {{productName}}',
        description: 'Choose how you want to log in',
        error: 'Failed to load login options. Please try again.',
        useApp: 'Use the {{productName}} app',
        useWebAuthn: 'Use your security key',
        useCode: 'Get a one-time code by email',
        usePassword: 'Use a password',
    },
    setupWebAuthn: {
        title: 'Set up a passkey',
        description: 'Placeholder: passkey setup is coming soon.',
        back: 'Back',
        name: 'Passkey name',
        namePlaceholder: 'e.g. my red Yubikey',
    },
    useMfaMethod: {
        title: 'Log in with {{productName}}',
        description:
            "The login method you used isn't secure enough for this service. Choose an extra secure method to continue.",
        error: 'Failed to load login options. Please try again.',
        useApp: 'Use the {{productName}} app',
        useWebAuthn: 'Use your security key',
        cannotUseApp: "Can't use the {{productName}} app?",
        abort: 'Abort login',
        abortWarningTitle: 'Abort login',
        abortWarning: "If you abort, you can't log in to {{serviceName}}.",
        confirmAbort: 'Yes, abort',
        cancelAbort: 'Back to login',
    },
    stepup: {
        title: 'Almost there',
        submit: 'Continue',
        proveIdentity: {
            title: 'Prove who you are',
            description:
                'Do you have an account at an educational or research institution?',
            institution: 'Use your institution account',
            alternatives:
                'No institution account? Choose one of the following methods:',
            bank: 'Use your bank',
            european: 'Use a European ID',
            footerQuestion:
                "Don't have a European ID or a bank that supports iDIN?",
            serviceDesk: 'Confirm at a service desk',
            back: 'Back',
            bankTitle: 'Use your bank',
            bankDescription:
                'With iDIN we verify who you are through your bank. You do not transfer any money.',
            bankMoreUrl: 'https://www.idin.nl/en/',
            bankMore: 'More about iDIN',
            bankMissing: 'Is your bank not listed?',
            bankError:
                'The list of banks could not be loaded. Please try again, or choose another method.',
            otherMethod: 'Choose another method',
        },
        serviceDesk: {
            title: 'Confirm who you are with your ID',
            description:
                'You can also confirm your identity at one of our eduID Service Desks.',
            stepsHeader: 'Follow these steps:',
            steps: [
                'Enter your full name as it appears on your ID (first and last name).',
                'Generate a personal verification code.',
                'Present your code and ID to an eduID Service Desk. They will verify your identity manually.',
            ],
            alertTitle: 'You will be redirected',
            redirectWarning:
                "We will redirect you to another website to enter your name. You won't be able to log in to {{serviceName}} immediately afterward; you will first need to contact an eduID Service Desk.",
            next: 'Enter your details',
        },
        validate_names: {
            description:
                'To continue to {{serviceName}}, your first name and last name must be verified by a trusted party.',
            alert: 'Your first name and last name must be verified by a trusted party.',
            footer: "Without verified names you can't access {{serviceName}}.",
        },
        linked_institution: {
            description:
                'To continue to {{serviceName}}, your eduID must be linked to an institution account.',
            alert: 'Connect your eduID to your institution',
            footer: "Without an institution account you can't access {{serviceName}}.",
        },
        affiliation_student: {
            description:
                'To continue to {{serviceName}}, you must prove that you are following education.',
            alert: 'You must prove that you are following education by connecting your eduID account to an official institution.',
            footer: "Without proof of enrolment in education you can't access {{serviceName}}.",
        },
        validate_names_external: {
            description:
                'To continue to {{serviceName}}, your identity must be verified by a trusted party.',
            alert: 'Your identity must be verified by a trusted party.',
            footer: "Without a verified identity you can't access {{serviceName}}.",
        },
        any_link: {
            description:
                'To continue to {{serviceName}}, your eduID must be linked to a trusted party.',
            alert: 'Your eduID account must be linked to a trusted party.',
            footer: "Without a linked account you can't access {{serviceName}}.",
        },
    },
    attributeMissing: {
        title: 'Account not linked!',
        info: [
            'Your eduID could not be linked. The trusted account with which you just logged in did not provide an EPPN.',
            'You can try to link to another institution or proceed to {{serviceName}}.',
        ],
    },
    linkOutcome: {
        retry: 'Retry',
        proceed: 'Proceed',
    },
    affiliationMissing: {
        title: 'Account linked, but…',
        info: [
            'Your eduID is successfully linked, however the institution you choose did not provide an affiliation.',
            'You can try to link to another institution or proceed to {{serviceName}}.',
        ],
    },
    validNameMissing: {
        title: 'Account linked, but…',
        info: [
            'Your eduID is successfully linked, however the institution you choose did not provide a valid name.',
            'You can try to link to another institution or proceed to {{serviceName}}.',
        ],
    },
    eppnAlreadyLinked: {
        title: 'Account not linked!',
        info: [
            'Your eduID could not be linked. The trusted account with which you just logged in, is already linked to a different eduID account: {{email}}.',
            'You can try to link to another institution or proceed to {{serviceName}}.',
        ],
    },
    subjectAlreadyLinked: {
        title: 'Account not verified!',
        info: [
            'Your eduID could not be verified. The external account with which you just logged in, is already linked to a different eduID account: {{email}}.',
            'You can try to verify your account again or proceed to {{serviceName}}.',
        ],
    },
    iapAssuranceMissing: {
        title: 'Account linked, but…',
        levelHigh: 'High',
        levelMedium: 'Medium',
        info: [
            'Your eduID is successfully linked, however the institution you choose did not provide the required {{level}} level of assurance.',
            'You can try to verify your identity via another trusted party or proceed to {{serviceName}}.',
        ],
    },
    confirmStepup: {
        title: 'Thanks!',
        conditionMet: 'All conditions are met.',
        submit: 'Go to {{serviceName}}',
        explanation: {
            linked_institution: 'Your eduID is connected to an official party.',
            validate_names:
                'Your first name and last name are verified by an official party.',
            validate_names_external:
                'Your identity is verified by a trusted party.',
            affiliation_student:
                'You have proven that you are following education by connecting your eduID account to an official party.',
            profile_mfa:
                'You have successfully logged in using the eduID app with multi-factor authentication.',
            any_link: 'Your eduID account is linked to a trusted party.',
        },
    },
    confirmExternalStepup: {
        title: '{{institution}} was connected successfully',
        description: 'The following information has been added to your eduID.',
        givenName: 'Verified given name',
        familyName: 'Verified family name',
        dateOfBirth: 'Verified date of birth',
        issuers: {
            idin: 'iDIN',
            eherkenning: 'eIDAS',
            studielink: 'Studielink',
            servicedesk: 'Service desk',
        },
    },
    nudgeApp: {
        title: 'Want to sign in quicker and more securely next time?',
        description:
            'Get the eduID app and securely sign in without passwords or accessing your email. It will only take a minute.',
        skip: 'No thanks',
        download: 'Get it now',
    },
    appRequired: {
        title: 'Almost there',
        description:
            'To continue to {{serviceName}} you must use the eduID app.',
        alertTitle: 'Secure login with an extra step',
        alertDescription:
            'With the eduID app, you log in extra securely and without a password. Installation is quick and easy.',
        refuse: 'I refuse',
        download: 'Download the eduID app',
        warningTitle: 'Get the eduID app',
        warning:
            'Login without the eduID app is not allowed. You will not be able to log in to {{serviceName}}.',
        confirmRefuse: 'I still refuse',
        passkeyFooter:
            'Can\'t use the eduID app? <a href="{{passkeyUrl}}">Use a passkey instead</a>',
    },
    getApp: {
        title: 'Activate your eduID app',
        description:
            'Download the eduID app (from SURF) in one of the app stores:',
        google: 'https://play.google.com/store/apps/details?id=nl.eduid',
        googleLabel: 'Google Play',
        apple: 'https://apps.apple.com/us/app/eduid/id1600756434',
        appleLabel: 'App Store',
        qr: 'QR code to install the eduID app',
        after: 'Did you already install the app? Please continue.',
        back: 'Back',
        next: 'Continue',
    },
    enrollApp: {
        scanTitle: 'Finish setup in the eduID app',
        scanDescription: 'Scan this QR code with your eduID app.',
        qrAlt: 'QR code to link the eduID app',
        openApp: 'Open the app on this device',
        finishTitle: 'Finish setup in the eduID app',
        finishDescription:
            'Follow the instructions in the app to finish the setup.',
        timeOutTitle: 'Session timeout',
        timeOutDescription: 'Your session timed out.',
        existingTitle: 'Setup not finished',
        existingDescription:
            'You already started linking the eduID app, but it is not active yet. Continue to set up a recovery method and finish.',
        existingResume: 'Continue setup',
        error: 'Something went wrong. Please try again.',
        retry: 'Try again',
    },
    recovery: {
        title: 'Almost ready',
        description:
            'Add a recovery method. If you can no longer use the eduID app, for example if you lose your mobile phone, you can use a recovery method to register the eduID app again.',
        phoneOption: 'Add a recovery phone number',
        backupOption: 'Request a recovery code',
        backupTitle: 'Keep the code in a safe place',
        backupDescription:
            'This code is currently active, but you can generate a new one at any time.',
        copy: 'Copy the code',
        copied: 'Copied',
        next: 'I saved the code. Continue',
        error: 'Something went wrong. Please try again.',
        retry: 'Try again',
    },
    phoneVerification: {
        title: 'Add a recovery phone number',
        description:
            'Your phone number is only used for security, for example to help you back into your account if you lose your app.',
        back: 'Back',
        label: 'Phone number',
        hint: 'We will text you a code to verify your number.',
        placeholder: '+31 612345678',
        submit: 'Verify this phone number',
        incorrect: 'Phone number is incorrect',
        rateLimited:
            'Too many requests to send an SMS. You are rate limited, please try again later.',
        error: 'Something went wrong. Please try again.',
        finalizedTitle: 'Existing recovery method',
        finalizedDescription:
            'You can not register a phone number, because you already have a recovery code as recovery method.',
        finalizedNext: 'Continue',
    },
    phoneConfirmation: {
        title: 'Check your phone',
        description:
            'Enter the six-digit code we sent to {{phoneNumber}} to continue.',
        inputLabel: 'Verification code',
        submit: 'Continue',
        incorrect: 'The code is incorrect',
        error: 'Something went wrong. Please try again.',
        maxAttempts: 'Maximum attempts reached. Resend the code or',
        changeNumber: 'use a different phone number',
        noCode: 'Did not receive a code?',
        resend: 'Resend code',
        resent: 'We sent you a new code.',
    },
};

export default pt;
