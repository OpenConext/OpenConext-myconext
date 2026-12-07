const nl = {
    code: 'NL',
    name: 'Nederlands',
    languages: {
        language: 'Language',
        en: 'Engels',
        nl: 'Nederlands',
    },
    landing: {
        header: {
            title: 'eduID Dashboard ',
            subTitle: 'Hallo {{name}}',
            login: 'Log in',
            sup: 'eduID Dashboard is alleen op uitnodiging beschikbaar.',
        },
        works: 'Hoe werkt het?',
        adminFunction: 'Medewerker',
        studentFunction: 'Student',
        info: [
            //Matrices met titels en infoblokken en of een functie een beheerdersfunctie is
            [
                'Beveiliging',
                '<p>eduID Dashboard is een beveiligd platform ontworpen om de identiteit te valideren van studenten die een identiteitscontrole hebben aangevraagd. Deze dienst waarborgt naleving van formele identificatienormen en biedt tegelijkertijd een gebruiksvriendelijk proces voor medewerkers en studenten. </p>',
                true,
            ],
            [
                'Compliance',
                '<p>Gebouwd om te voldoen aan de formele identificatievoorschriften en nauwkeurigheid bij identiteitsverificatie te garanderen. Vermindert fouten door een gestructureerd en stapsgewijs validatieproces</p>',
                true,
            ],
            [
                'Authenticatie',
                '<p>Medewerkers initiëren het verificatieproces met behulp van een unieke code die via e-mail naar de student wordt verzonden. Het systeem zorgt ervoor dat alleen studenten met geldige aanmeldingscodes door kunnen gaan met de identiteitscontrole.</p><br/> ',
                false,
            ],
        ],
        footer:
            '<p>De eduID Dashboard vereenvoudigt het identiteitsverificatieproces en zorgt voor veiligheid en efficiëntie.</p>' +
            "<p>Wil je meer weten? <a href='https://support.surfconext.nl/servicedesk-nl'>Lees verder</a>.</p>",
    },
    header: {
        title: 'eduID Dashboard',
        links: {
            logout: 'Logout',
        },
    },
    serviceDesk: {
        member: 'Dashboard lid',
    },
    theme: {
        light: 'Licht',
        dark: 'Donker',
    },
    navigation: {
        overview: 'Overzicht',
        stats: 'Statistieken',
        users: 'Gebruikers',
        identityCheck: 'Identiteitscontrole',
    },
    overview: {
        title: 'Overzicht',
        description:
            'Bekijk accounts van eduID-gebruikers, help ze weer toegang te krijgen en bevestig hun identiteit.',
        findUser: 'Gebruiker opzoeken',
        identityCheck: 'Identiteitscontrole uitvoeren',
        stats: 'Statistieken bekijken',
    },
    stats: {
        description:
            'Getoond worden de eduID accounts die gelinkt zijn aan {{organization}}.',
        accountsOverTime: 'Accounts in de tijd',
        total: 'Totaal aantal accounts',
        added: 'Nieuwe accounts',
        noData: 'Geen gegevens beschikbaar',
        loadError: 'De statistieken konden niet worden geladen',
        loading: 'We rekenen de cijfers door, speciaal voor jou',
    },
    users: {
        title: 'Gebruikers',
        description:
            'Doorzoek eduID accounts met een actieve link of invite rol voor jouw instelling.',
        search: 'Zoek op naam, e-mailadres of id…',
        mfaFilter: 'MFA methoden',
        affiliationFilter: 'Affiliation',
        roleFilter: 'SURF Access Rol',
        notLinked: 'Niet gelinkt',
        activeFilters: 'Actieve filters:',
        clearFilters: 'Filters wissen',
        removeFilter: 'Verwijder filter {{filter}}',
        resultCount: {
            one: '1 gebruiker',
            other: '{{formatted}} gebruikers',
        },
        allUsers: 'Alle gebruikers',
        blockedFilter: 'Blokkade',
        blocked: 'Geblokkeerd',
        notBlocked: 'Niet geblokkeerd',
        columns: {
            name: 'Naam',
            email: 'E-mailadres',
            mfa: 'MFA methode',
            affiliations: 'Affiliation(s)',
            roles: 'SURF Access Rol(len)',
            id: 'ID',
        },
        mfa: {
            app: 'Mobiele app',
            passkey: 'Passkey',
            password: 'Wachtwoord',
        },
        affiliation: {
            student: 'Student',
            employee: 'Medewerker',
            staff: 'Medewerker',
            affiliate: 'Affiliate',
            member: 'Lid',
            faculty: 'Docent',
            alum: 'Alumnus',
        },
        blockedUser: 'Geblokkeerd',
        previous: 'Vorige',
        next: 'Volgende',
        morePages: 'Meer pagina’s',
        summary: '{{from}} t/m {{to}} van de {{total}} gebruikers',
        empty: 'Geen gebruikers gevonden',
        emptyDescription:
            'Voor deze zoekopdracht zijn er geen resultaten gevonden.',
        error: 'De gebruikers konden niet worden opgehaald',
    },
    userDetail: {
        blockedToast: '{{name}} is geblokkeerd',
        unblockedToast: '{{name}} is gedeblokkeerd',
        mfaResetToast: 'De MFA-methode van {{name}} is verwijderd',
        back: 'Terug naar gebruikers',
        notFound: 'Deze gebruiker is niet gevonden',
        block: 'Blokkeren',
        unblock: 'Deblokkeren',
        verifiedWith: 'Geverifieerd met {{issuer}}',
        givenName: 'Voornaam',
        familyName: 'Achternaam',
        chosenName: 'Roepnaam',
        dateOfBirth: 'Geboortedatum',
        id: 'ID',
        eppn: 'ePPN',
        mfa: 'MFA methode',
        noMfa: 'Geen',
        reset: 'Resetten',
        loginCode: 'Stuur een inlogcode naar',
        email: 'E-mailadres',
        change: 'Wijzigen',
        verified: 'Geverifieerd',
        blocked: 'Geblokkeerd',
    },
    blocks: {
        title: 'Blokkades',
        active: 'Geblokkeerd door {{name}} op {{date}}',
        removed:
            'Geblokkeerd door {{name}} op {{date}}, opgeheven door {{removedBy}} op {{removedAt}}',
        removalReason: 'Opgeheven: {{reason}}',
    },
    activity: {
        you: ' (jij)',
        title: 'Activiteit',
        filter: 'Filter op type',
        allTypes: 'Alle types',
        empty: 'Nog geen activiteit',
        showMore: 'Toon meer',
        types: {
            account: 'Account',
            security: 'Beveiliging',
            institution: 'Instelling',
            service: 'Dienst',
        },
        events: {
            ACCOUNT_CREATED: 'Account aangemaakt',
            NAME_UPDATED: 'Naam gewijzigd naar {{name}}',
            LANGUAGE_CHANGED: 'Taal gewijzigd naar {{language}}',
            EMAIL_CHANGED: 'E-mailadres gewijzigd naar {{email}}',
            PASSWORD_ADDED: 'Wachtwoord toegevoegd',
            PASSWORD_UPDATED: 'Wachtwoord gewijzigd',
            PASSWORD_DELETED: 'Wachtwoord verwijderd',
            PASSKEY_ADDED: 'Passkey {{name}} toegevoegd',
            PASSKEY_RENAMED: 'Passkey hernoemd naar {{name}}',
            PASSKEY_DELETED: 'Passkey {{name}} verwijderd',
            APP_ACTIVATED: {
                default: 'eduID-app geactiveerd',
                phone: 'eduID-app geactiveerd met een telefoonnummer',
                recoveryCode: 'eduID-app geactiveerd met een herstelcode',
            },
            APP_DEACTIVATED: 'eduID-app gedeactiveerd',
            RECOVERY_METHOD_CHANGED: {
                default: 'Herstelmethode gewijzigd',
                phone: 'Herstelmethode gewijzigd naar een telefoonnummer',
                recoveryCode: 'Herstelmethode gewijzigd naar een herstelcode',
            },
            INSTITUTION_LINKED: 'Instelling {{institution}} gekoppeld',
            INSTITUTION_REMOVED: 'Instelling {{institution}} verwijderd',
            PREFERRED_INSTITUTION_CHANGED:
                'Voorkeursinstelling gewijzigd naar {{institution}}',
            IDENTITY_VERIFIED: 'Identiteit bevestigd door {{institution}}',
            IDENTITY_REMOVED:
                'Bevestigde identiteit van {{institution}} verwijderd',
            CONTROL_CODE_CREATED:
                'Controlecode voor de servicedesk aangevraagd',
            CONTROL_CODE_DELETED: 'Controlecode voor de servicedesk verwijderd',
            CONTROL_CODE_REJECTED:
                'Controlecode afgekeurd door {{name}}{{you}}',
            SERVICE_REMOVED: 'Inloggegevens van {{service}} verwijderd',
            TOKENS_REMOVED: 'Toegang van een dienst ingetrokken',
            BLOCKED_ACCOUNT: 'Geblokkeerd door {{name}}{{you}}',
            DEBLOCKED_ACCOUNT: 'Gedeblokkeerd door {{name}}{{you}}',
            MFA_RESET: 'MFA methode gereset door {{name}}{{you}}',
            SERVICE_FIRST_LOGIN: 'Eerste keer ingelogd bij {{service}}',
            SERVICE_LAST_LOGIN: 'Laatst ingelogd bij {{service}}',
        },
    },
    issuers: {
        idin: 'iDIN',
        eherkenning: 'eIDAS',
        studielink: 'Studielink',
        serviceDesk: 'Servicedesk',
        servicedesk: 'Servicedesk',
    },
    blockUser: {
        title: 'Toegang blokkeren?',
        question:
            'Weet je zeker dat je de toegang van het eduID van {{name}} bij {{institution}} wilt blokkeren?',
        info: {
            institution:
                'Deze persoon kan met dit eduID niet meer inloggen bij diensten van {{institution}}.',
            active: 'Het eduID zelf blijft actief en bruikbaar voor diensten van andere instellingen.',
            indefinite:
                'De blokkade geldt voor onbepaalde tijd; je kunt deze later altijd weer opheffen.',
            notice: 'Deze persoon krijgt geen automatisch bericht over deze blokkering.',
        },
        cancel: 'Annuleren',
        reason: 'Reden voor blokkeren',
        confirm: 'Blokkeren',
        error: 'De gebruiker kon niet worden geblokkeerd',
    },
    unblockUser: {
        title: 'Toegang herstellen?',
        question:
            'Weet je zeker dat je de toegang van het eduID van {{name}} bij {{institution}} wilt herstellen? Deze persoon kan daarna met dit eduID weer inloggen bij diensten van {{institution}}.',
        cancel: 'Annuleren',
        reason: 'Reden voor deblokkeren',
        confirm: 'Deblokkeer',
        error: 'De gebruiker kon niet worden gedeblokkeerd',
    },
    resetMfa: {
        title: 'MFA-methode verwijderen',
        forUser: 'Voor {{name}}',
        confirm: 'Verwijder MFA-methode',
        dialog: {
            title: 'MFA-methode verwijderen?',
            explanation:
                'Je verwijdert de MFA-methode van dit eduID. Hierdoor is het eduID minder goed beschermd. De gebruiker kan hierna zelf opnieuw een MFA-methode instellen in de eduID app of op',
            cancel: 'Annuleren',
        },
        error: 'De MFA-methode kon niet worden verwijderd',
    },
    documentCheck: {
        photo: 'De persoon lijkt op de foto in het document',
        valid: 'Het document is nog geldig',
        familyName: 'De achternaam in het document:',
        givenName: 'De voornamen in het document:',
        dateOfBirth: 'De geboortedatum in het document:',
        documentId: 'Vul de laatste 6 karakters van het document in',
        back: 'Ga terug',
    },
    changeEmail: {
        title: 'E-mailadres wijzigen',
        formTitle: 'Wijzig e-mailadres',
        forUser: 'Voor {{name}}',
        proceed: 'Ga door',
        current: 'Huidige e-mailadres',
        newEmail: 'Nieuw e-mailadres',
        info: 'Na opslaan wordt een e-mail verstuurd met een link om de eigenaarschap van dit e-mailadres te bevestigen. Het e-mailadres wordt gewijzigd na het klikken op de link.',
        cancel: 'Annuleren',
        save: 'Opslaan',
        invalid: 'Vul een geldig e-mailadres in',
        same: 'Dit is al het e-mailadres van deze gebruiker',
        duplicate: 'Er bestaat al een account met dit e-mailadres',
        notAllowed: 'Dit e-mailadres is niet toegestaan',
        error: 'Het e-mailadres kon niet worden gewijzigd',
        sentToast: 'Er is een bevestigingslink verstuurd naar {{email}}',
    },
    identityCheck: {
        title: 'Identiteitscontrole',
        codeTitle: 'Vul de controlecode in',
    },
    info: {
        title: 'Verifieer iemands identiteit',
        subTitle:
            'Een eduID gebruiker heeft een afspraak gemaakt om zijn identiteit te laten verifiëren.',
        verify1: 'Vraag naar <strong>een eduID verificatie code</strong>',
        verify2:
            'Deze code heeft de gebruiker eerder gegenereerd in de eduID applicatie.',
        verify3:
            'Heeft de gebruiker géén code, vraag de gebruiker deze dan alsnog te maken door het verificatieprocess in eduID te starten.',
    },
    verification: {
        header: 'Voer de eduID verificatie code in',
        proceed: 'Ga door',
        error: 'Geen gebruiker gevonden voor de verificatiecode {{code}}',
        info: 'Deze code heeft de persoon gegenereerd in eduID',
    },
    control: {
        forCode: 'Voor code',
        restart: 'Start opnieuw',
        proceed: 'Bevestigen',
        reject: 'Afkeuren',
        error: "Er is een onverwachte fout opgetreden. Neem dan contact op met <a href='mailto:servicedesk@surf.nl>?subject=Referentie {{reference}}'>eduID Dashboard</a>",
        info: 'Controleer het identiteitsbewijs van deze persoon',
        validDocuments:
            'Geldige documenten: paspoorten, EER ID-kaarten, Nederlandse rijbewijzen en Nederlandse verblijfsvergunningen',
        inValidDocuments:
            'Kopieën, OV-kaarten en studentenkaarten zijn geen geldige documenten',
        isValid: 'Klopt dit allemaal?',
        validations: {
            photo: 'De persoon lijkt op de foto in het document',
            valid: 'Het document is nog geldig',
            lastName:
                'De achternaam in het document: <span>{{lastName}}</span>',
            firstName:
                'De voornamen in het document: <span>{{firstName}}</span>',
            dayOfBirth:
                'De geboortedatum in het document: <span>{{dayOfBirth}}</span>',
        },
        invalidDate:
            'De geboortedatum heeft een ongeldig formaat, selecteer eerst de juiste geboortedatum door op de kalendar knop rechts te drukken',
        validDate: 'De geboortedatum is nu correct en kan worden bevestigd',
        idDocument:
            'Vul de <span>laatste 6 karakters</span> van het document in',
    },
    forbidden: {
        info: 'Helaas heb je geen toegang tot het eduID Dashboard. Als je uitlogt, dan kan je het opnieuw proberen met een andere account',
        logout: 'Uitloggen',
    },
    missingAttributes: {
        title: 'Je instelling heeft niet alle benodigde gegevens aangeleverd',
        info: 'Je kunt niet inloggen op het eduID Dashboard, omdat de identity provider van je instelling niet alle attributen vrijgeeft die we nodig hebben.',
        contact:
            "Neem contact op met SURF via <a href='mailto:servicedesk@surf.nl?subject=eduID Dashboard: ontbrekende attributen'>servicedesk@surf.nl</a> en vermeld de naam van je instelling.",
        back: 'Terug naar de loginpagina',
    },
    confirmation: {
        header: 'De identiteit van de persoon is bevestigd',
        info: 'De persoon ziet vanaf nu in Mijn eduID een vinkje voor de persoonsgegevens.',
        viewEduId: 'eduID bekijken',
        restart: 'Nieuwe controle starten',
    },
    rejectIdentity: {
        title: 'Identiteit afkeuren?',
        question:
            'Weet je zeker dat je de identiteit van {{name}} wilt afkeuren? Dit kan niet ongedaan worden gemaakt.',
        info: {
            code: 'De controlecode wordt direct ongeldig.',
            unverified: 'De identiteit wordt niet bevestigd in de eduID.',
            retry: 'Om het opnieuw te proberen moet deze persoon in eduID een nieuwe controlecode aanvragen.',
            notice: 'Deze persoon krijgt geen automatisch bericht over deze afkeuring.',
            activity:
                'De afkeuring wordt met jouw naam vastgelegd in de activiteiten van de eduID.',
        },
        cancel: 'Annuleren',
        confirm: 'Afkeuren',
    },
    rejection: {
        header: 'De identiteit kon niet worden bevestigd',
        info: 'De controlecode is niet langer geldig omdat het identiteitsbewijs niet voldeed.',
    },
    footer: {
        terms: 'Gebruiksvoorwaarden',
        termsLink: 'https://support.surfconext.nl/terms-nl',
        privacy: 'Privacybeleid',
        privacyLink: 'https://support.surfconext.nl/privacy-nl',
        surfLink: 'https://surf.nl',
        select_locale: 'Kies jouw taal',
    },
};

export default nl;
