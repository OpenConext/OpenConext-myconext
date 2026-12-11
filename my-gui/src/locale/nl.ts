import type { AppTranslation } from '@myconext/shared-gui';

const nl: AppTranslation = {
    globalVariables: {
        productName: 'eduID',
    },
    code: 'NL',
    languages: {
        language: 'Taal',
        en: 'Engels',
        nl: 'Nederlands',
        pt: 'Portugees',
    },
    common: {
        loading: 'Laden...',
        error: 'Er is iets misgegaan',
    },
    logo: {
        eduid: 'eduID',
        surf: 'SURF',
    },
    navigation: {
        menu: 'Menu',
        home: 'Home',
        identity: 'Identiteit',
        institutions: 'Instellingen',
        security: 'Beveiliging',
        activity: 'Activiteit',
    },
    account: {
        download: {
            title: 'Download',
            info: 'De download van je persoonlijke gegevens van je eduID-account bevat alle informatie die we over je hebben. Het bevat ook technische sleutels en referenties.',
            cancel: 'Nee, terug',
            action: 'Download',
        },
        delete: {
            title: 'Je eduID verwijderen?',
            warning:
                'Dit kun je niet ongedaan maken. Je verliest je unieke eduID-nummer: een nieuwe eduID met hetzelfde e-mailadres krijgt een nieuw nummer, en sommige websites zien je dan als nieuwe gebruiker. Websites die aan je eduID gekoppeld zijn, verwijderen je gegevens niet automatisch.',
            confirm: "Typ '{{keyword}}' om te bevestigen.",
            keyword: 'verwijder',
            cancel: 'Annuleren',
            action: 'Account verwijderen',
        },
    },
    userMenu: {
        downloadData: 'Accountgegevens downloaden',
        deleteAccount: 'Account verwijderen',
        darkMode: 'Donkere modus',
        lightMode: 'Lichte modus',
        logout: 'Uitloggen',
    },
    footer: {
        privacy: 'Privacy & voorwaarden',
        privacyUrl: 'https://eduid.nl/privacy/',
        about: 'Over eduID',
        aboutUrl: 'https://eduid.nl',
    },
    feedback: {
        title: 'Feedback geven',
        info: 'Bevalt wat je ziet? Heb je een suggestie? Laat ons hier weten wat je ervan vindt.',
        disclaimer:
            'We gebruiken deze informatie om problemen op te lossen, onze producten te verbeteren en je te helpen. We kunnen contact met je opnemen over je feedback. Voor meer informatie, raadpleeg onze <a target="_blank" rel="noopener noreferrer" href="https://eduid.nl/privacy/">Privacyverklaring</a>.',
        help: 'Hulp nodig?',
        helpInfo:
            'Voor vragen of problemen kun je contact opnemen via <a href="mailto:{{email}}">{{email}}</a>',
        flash: 'Je feedback is verzonden. Bedankt!',
        widgetLabel: 'Feedback',
        cancel: 'Annuleren',
        submit: 'Versturen',
        includeScreenshot:
            'Ik ga akkoord dat automatisch een screenshot van de huidige pagina wordt bijgevoegd bij het feedbackbericht',
        tooLarge:
            'De screenshot is te groot (max. 5 MB). Hij is niet bijgevoegd.',
        preview: {
            to: 'Aan',
            from: 'Van',
            subject: 'Onderwerp',
            date: 'Datum',
            subjectLineInfo: 'Voorbeeld van de feedbackmail',
            subjectLine: 'eduID feedback',
            messagePlaceholder: 'Je bericht verschijnt hier...',
            screenshotLabel: 'Bijgevoegde screenshot',
            greeting: 'Hallo,',
            providedFeedback: '{{name}} heeft de volgende feedback gegeven:',
            followUp: 'Vervolgvragen kunnen worden gestuurd naar {{email}}',
        },
    },
    notifications: {
        gotIt: 'Begrepen',
    },
    home: {
        title: 'Welkom {{name}}',
        lead: 'Hier bekijk en wijzig je je gegevens, bepaal je hoe je inlogt en beheer je aan welke instellingen en diensten je account gekoppeld is.',
        serviceDesk: {
            title: 'Ga langs bij een eduID-servicedesk',
            description:
                'Laat je code en identiteitsbewijs zien bij een servicedesk om te bevestigen wie je bent.',
            showCode: 'Toon code',
            locations: 'Bekijk servicedesks',
        },
        intro: {
            title: 'Wat is eduID?',
            description:
                'eduID is jouw persoonlijke account waarmee je inlogt bij onderwijs- en onderzoeksinstellingen in Nederland, of je nu student, medewerker of professional bent. Je eduID blijft van jou, ook als je van instelling of baan verandert.',
            dismiss: 'Begrepen, verbergen',
        },
        cards: {
            identity: {
                title: 'Identiteit',
                unverified: 'Nog niet bevestigd',
                verified: 'Bevestigd',
            },
            institutions: {
                expired: 'Verlopen',
                title: 'Instellingen',
                none: 'Nog geen koppeling',
                count: {
                    one: '{{count}} koppeling',
                    other: '{{count}} koppelingen',
                },
            },
            security: {
                title: 'Beveiliging',
                none: 'Geen inlogmethode ingesteld',
                count: {
                    one: 'Eén inlogmethode ingesteld',
                    other: '{{count}} inlogmethodes ingesteld',
                },
            },
            activity: {
                title: 'Activiteit',
            },
        },
        activity: {
            empty: 'Nog geen activiteit',
            title: 'Recente activiteit',
            viewAll: 'Bekijk alle activiteit',
        },
    },
    activity: {
        title: 'Activiteit',
        lead: 'Hier bekijk je waar je bent ingelogd met je eduID.',
        services: {
            title: 'Applicaties waarop je bent ingelogd via eduID',
            empty: 'Je hebt eduID nog niet gebruikt om in te loggen bij een applicatie.',
            loggedIn: 'Ingelogd {{time}}',
            access: 'Heeft toegang tot je eduID-gegevens.',
            accessGiven: 'Toegang gegeven op',
            accessExpires: 'Toegang verloopt op',
            uniqueEduId: 'Uniek eduID',
            firstLogin: 'Eerste login',
            lastLogin: 'Laatste login',
            homePage: 'Homepagina',
            deleteLogin: 'Verwijder logingegevens',
            revoke: 'Toegang intrekken',
            deleteDialog: {
                title: 'Verwijder logingegevens',
                question:
                    'Weet je zeker dat je de koppeling met applicatie {{name}} wilt verwijderen?',
                info: 'Deze applicatie herkent je wellicht niet meer de volgende keer dat je inlogt en je persoonlijke gegevens bij deze applicatie zijn daardoor mogelijk niet meer toegankelijk. Je hebt nog een account bij de applicatie zelf. Als je dat wilt laten verwijderen, doe dat dan rechtstreeks bij de applicatie.',
                action: 'Ja, verwijder',
            },
            revokeDialog: {
                title: 'Toegang intrekken',
                question:
                    'Weet je zeker dat je de toegang voor {{name}} wilt intrekken?',
                info: 'De applicatie heeft dan geen toegang meer tot je gegevens namens jou.',
                action: 'Ja, trek in',
            },
            cancel: 'Annuleren',
        },
        showMore: 'Toon meer',
        all: 'Alle activiteit',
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
            CONTROL_CODE_REJECTED: 'Controlecode afgekeurd door de servicedesk',
            SERVICE_REMOVED: 'Inloggegevens van {{service}} verwijderd',
            TOKENS_REMOVED: 'Toegang van een dienst ingetrokken',
            BLOCKED_ACCOUNT:
                'Toegang tot de diensten van een instelling geblokkeerd door de servicedesk',
            DEBLOCKED_ACCOUNT:
                'Blokkade van de diensten van een instelling opgeheven door de servicedesk',
            MFA_RESET: 'Meerstapsverificatie gereset door de servicedesk',
            SERVICE_FIRST_LOGIN: 'Eerste keer ingelogd bij {{service}}',
            SERVICE_LAST_LOGIN: 'Laatst ingelogd bij {{service}}',
        },
    },
    identity: {
        title: 'Jouw identiteit',
        lead: 'Bekijk en wijzig de gegevens die websites en apps van je zien als je met eduID inlogt.',
        edit: 'Wijzig',
        view: 'Bekijk',
        verifiedData: { title: 'Jouw bevestigde gegevens' },
        chosenName: 'Roepnaam',
        dateOfBirth: 'Geboortedatum',
        verifiedBy: 'Bevestigd door {{name}} op {{date}}',
        details: {
            verifiedBy: 'Bevestigd door',
            firstName: 'Voornaam',
            lastName: 'Achternaam',
            receivedOn: 'Ontvangen op',
            validUntil: 'Geldig tot',
        },
        editChosenName: {
            title: 'Wijzig je roepnaam',
        },
        issuers: {
            idin: 'iDIN',
            eherkenning: 'eIDAS',
            studielink: 'Studielink',
            servicedesk: 'Servicedesk',
        },
        unverified: {
            title: 'Nog niet bevestigd',
            description:
                'Sommige apps vereisen dat je bevestigt wie je bent bij een vertrouwde partij.',
            button: 'Bevestig je identiteit',
        },
        name: {
            label: 'Naam',
            edit: 'Wijzig',
        },
        editName: {
            title: 'Wijzig je naam',
            givenName: 'Voornaam',
            familyName: 'Achternaam',
            save: 'Opslaan',
            cancel: 'Annuleren',
        },
        verify: {
            title: 'Bevestig je identiteit',
            institutionQuestion:
                'Heb je een account bij een onderwijs- of onderzoeksinstelling?',
            institution: 'Gebruik je instellingsaccount',
            otherMethods:
                'Geen instellingsaccount? Kies dan een van de volgende methoden',
            bank: 'Gebruik je bank',
            european: 'Gebruik een Europees ID',
            bankTitle: 'Gebruik je bank',
            bankDescription:
                'Met iDIN controleren we via de bank wie je bent. Je maakt geen geld over.',
            bankMoreUrl: 'https://www.idin.nl/',
            bankMore: 'Meer over iDIN',
            bankMissing: 'Staat je bank er niet tussen?',
            noOtherMethod:
                'Heb je geen Europees ID of bank die iDIN ondersteunt?',
            serviceDesk: 'Bevestig bij een servicedesk',
            otherMethod: 'Gebruik een andere manier',
            bankLoading: 'Banken laden...',
            bankBack: 'Terug',
        },
        serviceDesk: {
            formTitle: 'Bevestig wie je bent',
            formInfo:
                'Vul eerst de gegevens van je identiteitsbewijs in, daarna krijg je een controlecode die je laat zien bij een eduID-servicedesk.',
            validIdsTitle: 'Geldige identiteitsbewijzen',
            validIds:
                'Paspoort, ID-kaart, Nederlands rijbewijs, EEA*-kaart of Nederlandse verblijfsvergunning. Niet geldig: kopieën, studentenkaarten of OV-kaarten.',
            eeaNote:
                '*EEA: alle EU-lidstaten + Liechtenstein, Noorwegen en IJsland.',
            continue: 'Doorgaan',
            lastName: 'Achternaam',
            firstName: 'Voornamen',
            dateOfBirth: 'Geboortedatum',
            day: 'Geboortedag',
            month: 'Maand',
            year: 'Jaar',
            errorLastName: 'Vul een achternaam in',
            errorFirstName: 'Vul een voornaam in',
            errorDay: 'Vul een geldige dag in (1-31)',
            errorMonth: 'Vul een geldige maand in (1-12)',
            errorYear: 'Vul een geldig jaar in (4 cijfers)',
            errorDate: 'Deze datum bestaat niet',
            proceed: 'Sluiten',
            codeTitle: 'Je controlecode',
            codeInfo: {
                one: 'Je krijgt ook een e-mail met deze code. De code is nog {{count}} dag geldig en is bedoeld voor:',
                other: 'Je krijgt ook een e-mail met deze code. De code is nog {{count}} dagen geldig en is bedoeld voor:',
            },
            typo: 'Typfout gemaakt?',
            typoLink: 'Pas gegevens aan',
            todo: 'Wat moet je nu doen?',
            todoDetails:
                'Maak een afspraak met een eduID Service Desk (digitaal of op locatie). Laat tijdens je afspraak je controlecode en identiteitsbewijs zien.',
            locations: 'Bekijk eduID Service Desks',
            locationsUrl: 'https://eduID.nl/servicedesk',
            back: 'Terug naar overzicht',
            rethink:
                'Wil je toch op een andere manier bewijzen wie je bent? Verwijder dan eerst je controlecode.',
            delete: 'Verwijder controlecode',
            errorTitle: 'Fout opgetreden',
            errorInfo:
                'De servicedesk is momenteel niet bereikbaar. Neem voor ondersteuning contact op met',
            bannerTitle: 'Wachten op de servicedesk',
            banner: 'Bevestig je identiteit bij een eduID Service Desk. Dit doe je door je identiteitsbewijs en controlecode te laten zien.',
            showCode: 'Toon code',
        },
    },
    institutions: {
        title: 'Instellingen',
        lead: 'Koppel onderwijs- of onderzoeksinstellingen om toegang te krijgen tot gerelateerde diensten.',
        added: 'Toegevoegd {{time}}',
        add: 'Instelling koppelen',
        learnMore: 'Lees meer',
        learnMoreUrl: 'https://eduid.nl?lang=nl',
        expired: 'Verlopen',
        empty: {
            title: 'Geen gekoppelde instellingen',
        },
        linked: {
            title: 'Je hebt bevestigd wie je bent',
            intro: 'De volgende gegevens zijn gekoppeld aan je eduID:',
            alsoLinked:
                'Hiermee is ook de volgende instelling aan je eduID gekoppeld:',
            choose: 'We hebben nieuwe gegevens ontvangen. Kies van welke instelling je je naam wilt gebruiken:',
            new: 'Nieuw',
            current: 'Huidig',
            dateOfBirth: 'Geboortedatum',
            continue: 'Doorgaan',
        },
        details: {
            firstName: 'Voornaam',
            lastName: 'Achternaam',
            role: 'Rol',
            receivedOn: 'Ontvangen op',
            validUntil: 'Geldig tot',
        },
        roles: {
            student: 'student',
            employee: 'medewerker',
            staff: 'personeel',
            faculty: 'docent',
            member: 'lid',
            affiliate: 'extern',
            alum: 'alumnus',
        },
        delete: {
            button: 'Verificatie verwijderen',
            title: 'Instelling verwijderen?',
            question:
                'Weet je zeker dat je de koppeling met deze instelling wilt verwijderen?',
            info: "Sommige diensten vereisen dat je eduID is gekoppeld aan een instelling. Gebruik je later zo'n dienst? Dan kan het zijn dat je opnieuw moet koppelen.",
            cancel: 'Annuleren',
            action: 'Verwijderen',
        },
    },
    app: {
        get: {
            googleLabel: 'Google Play',
            appleLabel: 'App Store',
            title: 'Activeer je eduID-app',
            info: 'Download de eduID-app (van SURF) in een van de app-stores:',
            qr: 'QR-code om de eduID-app te installeren',
            google: 'https://play.google.com/store/apps/details?id=nl.eduid',
            apple: 'https://apps.apple.com/us/app/eduid/id1600756434',
            after: 'Heb je de app al geïnstalleerd? Ga dan door.',
            cancel: 'Annuleren',
            next: 'Ga door',
        },
        enroll: {
            scanTitle: 'Voltooi de installatie in de eduID-app',
            scanInfo: 'Scan deze QR-code met je eduID-app.',
            qr: 'QR-code om de eduID-app te koppelen',
            open: 'Open de app op dit apparaat',
            finishTitle: 'Voltooi de installatie in de eduID-app',
            finishInfo:
                'Volg de instructies in de app om de installatie te voltooien.',
            timeoutTitle: 'Sessie verlopen',
            timeoutInfo:
                'Je sessie is verlopen. Sluit dit venster en probeer het opnieuw.',
            existingTitle: 'Installatie niet afgerond',
            existingInfo:
                'Je bent al begonnen met het koppelen van de eduID-app, maar de app is nog niet actief. Ga door om een herstelmethode in te stellen en af te ronden.',
            resume: 'Installatie afronden',
            close: 'Sluiten',
        },
        recovery: {
            changeTitle: 'Herstelmethode wijzigen',
            changeInfo:
                'Kies hoe je je eduID-app kunt herstellen als je die niet meer kunt gebruiken. Je huidige herstelmethode werkt dan niet meer.',
            title: 'Bijna klaar',
            info: 'Voeg een herstelmethode toe. Als je de eduID-app niet meer kunt gebruiken, bijvoorbeeld bij verlies van je mobiele telefoon, kun je met een herstelmethode de eduID-app opnieuw registreren.',
            noPhone: 'Kun je geen telefoonnummer opgeven?',
            back: 'Terug',
            phone: {
                option: 'Hersteltelefoonnummer toevoegen',
                title: 'Telefoonnummer toevoegen',
                info: 'Met je telefoonnummer krijg je weer toegang tot je eduID-app als je die ooit kwijtraakt.',
                label: 'Telefoonnummer',
                placeholder: '+31 612345678',
                incorrect: 'Telefoonnummer is onjuist',
                rateLimited:
                    'Je hebt te vaak een onjuiste verificatiecode ingevoerd. Wacht even voordat je het opnieuw probeert.',
                send: 'Stuur code',
                hint: 'Je ontvangt een code om je nummer te bevestigen',
            },
            sms: {
                title: 'Controleer je telefoon',
                info: 'Voer de zescijferige code in die we naar je telefoon hebben gestuurd om door te gaan.',
                label: 'Verificatiecode',
                incorrect: 'De code is onjuist',
                maxAttempts:
                    'Maximum aantal pogingen bereikt. Gebruik een ander telefoonnummer of vraag een nieuwe code aan.',
                resend: 'Nieuwe code',
                confirm: 'Bevestigen',
            },
            backup: {
                option: 'Herstelcode aanvragen',
                title: 'Bewaar de code op een veilige plek',
                info: 'Deze code is nu actief, maar je kunt op elk moment een nieuwe genereren.',
                copy: 'Kopieer de code',
                copied: 'Gekopieerd',
                next: 'Ik heb de code bewaard. Doorgaan',
            },
            congrats: {
                title: 'Klaar voor gebruik!',
                info: 'Je kunt de app vanaf nu gebruiken om in te loggen.',
                next: 'Verder',
            },
        },
        stepUp: {
            pushTitle: 'Controleer je eduID app',
            pushInfo:
                'We hebben een pushmelding naar je app gestuurd om te controleren dat jij het bent.',
            scanTitle: 'Scan deze QR-code met je eduID app',
            qr: 'QR-code om te bevestigen met de eduID app',
            noNotification: 'Geen melding?',
            qrLink: 'Maak een QR-code',
            qrPostfix: 'en scan deze.',
            offline: 'Toont je telefoon een code?',
            offlineLink: 'Code invoeren',
            codeLabel: 'Code uit je eduID app',
            wrongCode: 'De code is niet juist.',
            open: 'Open de app op dit apparaat',
            lost: 'Je app kwijt?',
            lostLink: 'Lees hoe je een nieuwe moet registreren',
            lostUrl: 'https://eduid.nl/help',
            timeoutTitle: 'Sessie verlopen',
            timeoutInfo:
                'Je sessie is verlopen. Sluit dit venster en probeer het opnieuw.',
            suspended: 'De controle van je eduID app is mislukt.',
            suspendedMinutes: {
                one: 'Je moet {{count}} minuut wachten voordat je het opnieuw kan proberen.',
                other: 'Je moet {{count}} minuten wachten voordat je het opnieuw kan proberen.',
            },
            notSuspended: 'Je kan het opnieuw proberen.',
            cancel: 'Annuleren',
        },
        deactivate: {
            title: 'Deactiveer je eduID-app',
            info: 'Je kunt je eduID-app deactiveren als je de app opnieuw wilt installeren of als je een nieuw apparaat hebt.',
            sendInfo:
                'Ga door om een verificatiecode te ontvangen. Die heb je nodig om de app te deactiveren.',
            codeInfo: 'Vul de verificatiecode in die je hebt ontvangen.',
            recoveryInfo:
                'Vul de herstelcode in die je tijdens de installatie van de eduID-app hebt bewaard.',
            codeLabel: 'Verificatiecode',
            recoveryLabel: 'Herstelcode',
            wrongCode: 'Verkeerde code. Probeer het opnieuw.',
            maxAttempts:
                'Maximum aantal pogingen bereikt. Neem contact op met help@eduid.nl voor hulp.',
            sendError:
                'We konden geen verificatiecode versturen. Probeer het later opnieuw.',
            cancel: 'Annuleren',
            next: 'Ga door',
            action: 'Deactiveren',
        },
    },
    security: {
        title: 'Beveiliging',
        lead: 'Beheer je inlog- en herstelmethoden om je eduID veilig te houden.',
        change: 'Wijzigen',
        single: {
            title: 'Zorg dat je altijd toegang houdt',
            description:
                'Je hebt nu één manier om in te loggen. Raak je die kwijt, dan verlies je ook toegang tot de diensten die je met je eduID gebruikt. Stel hieronder een extra inlogmethode in.',
        },
        recovery: {
            title: 'Herstelmethode',
            code: 'Herstelcode',
            codeInfo: 'Bewaar je herstelcode op een veilige plek',
            phone: 'Hersteltelefoonnummer',
            phoneInfo: 'Je ontvangt een code op ** ** *** {{phone}}',
        },
        emailFlow: {
            confirmFailed:
                'Deze link is niet meer geldig. Vraag op de beveiligingspagina een nieuwe verificatiecode aan.',
            title: 'E-mailadres wijzigen',
            newEmail: 'Nieuw e-mailadres',
            hint: 'Naar dit adres wordt een code gestuurd.',
            request: 'Verificatiecode aanvragen',
            cancel: 'Annuleren',
            invalid: 'Vul een geldig e-mailadres in',
            same: 'Dit is al je e-mailadres',
            duplicate: 'Er bestaat al een account met dit e-mailadres',
            outstandingTitle: 'Openstaande wachtwoordaanvraag',
            outstandingInfo:
                'Je hebt onlangs een code aangevraagd om je wachtwoord te wijzigen. Die code is dan niet meer geldig. Je ontvangt een nieuwe code om dit e-mailadres te bevestigen.',
            codeTitle: 'Voer verificatiecode in',
            codeSentTo: 'Voer de code in die is verstuurd naar',
            codeLabel: 'Verificatiecode',
            wrongCode: 'De ingevulde code is onjuist.',
            resendPrompt: 'Geen e-mail ontvangen? Kijk in je spamfolder, of',
            resend: 'stuur een nieuwe code',
            resent: 'We hebben je een nieuwe code gestuurd.',
            confirm: 'Bevestigen',
        },
        active: 'Actieve inlogmethoden',
        recommended: 'Aanbevolen inlogmethode',
        other: 'Andere inlogmethoden',
        email: {
            title: 'Stuur een inlogcode',
            description: 'Naar {{email}}',
        },
        password: {
            title: 'Wachtwoord',
            description: 'Toegevoegd op {{date}}',
            add: 'Wachtwoord toevoegen',
            flow: {
                cancel: 'Annuleren',
                confirm: 'Bevestigen',
                addTitle: 'Wachtwoord toevoegen',
                updateTitle: 'Wachtwoord wijzigen of verwijderen',
                addInfo:
                    'We sturen je een e-mail met een verificatiecode. Nadat je de code invult, kun je een wachtwoord toevoegen.',
                updateInfo:
                    'We sturen je een e-mail met een verificatiecode. Nadat je de code invult, kun je je wachtwoord wijzigen of verwijderen.',
                outstandingTitle: 'Openstaande e-mailwijziging',
                outstandingInfo:
                    'Je hebt recent een code ontvangen om een nieuw e-mailadres te bevestigen. Die code is niet langer geldig. Je ontvangt een nieuwe code om dit wachtwoordverzoek te bevestigen.',
                codeTitle: 'Voer verificatiecode in',
                codeSentTo: 'Voer de code in die is verstuurd naar',
                codeLabel: 'Verificatiecode',
                codeError: 'Verkeerde code. Probeer het opnieuw.',
                resendPrompt: 'Geen e-mail ontvangen? Kijk in je spammap, of',
                resend: 'stuur een nieuwe code',
                resent: 'We hebben je een nieuwe code gestuurd.',
                newTitle: 'Nieuw wachtwoord instellen',
                changeTitle: 'Wachtwoord wijzigen',
                disclaimer:
                    'Kies een wachtwoord van minimaal 8 karakters, met een maximum van 128 karakters.',
                newPassword: 'Nieuw wachtwoord',
                confirmPassword: 'Bevestig nieuw wachtwoord',
                showPassword: 'Toon wachtwoord',
                hidePassword: 'Verberg wachtwoord',
                mismatch: 'De wachtwoorden komen niet overeen.',
                tooLong:
                    'Je wachtwoord is te lang. Gebruik maximaal 128 karakters.',
                tooWeak:
                    'Dit wachtwoord is te vaak gebruikt of makkelijk te raden. Kies een ander wachtwoord.',
                expired: 'De code om je wachtwoord in te stellen is verlopen.',
                expiredAction: 'Stuur een nieuwe code',
                save: 'Wachtwoord opslaan',
                delete: 'Wachtwoord verwijderen',
                deleteTitle: 'Wachtwoord verwijderen?',
                deleteInfo:
                    'Weet je zeker dat je je wachtwoord wilt verwijderen? Het is hierna niet meer mogelijk om in te loggen met dit wachtwoord.',
                deleteAction: 'Verwijderen',
                back: 'Terug',
            },
        },
        passkey: {
            title: 'Passkey',
            description: '{{name}}, toegevoegd op {{date}}',
            add: 'Passkey toevoegen',
            flow: {
                addTitle: 'Passkey toevoegen',
                addInfo:
                    'Een passkey is een los of ingebouwd apparaat dat strikt persoonlijk van jou is, waarmee je kunt bewijzen dat jij de eigenaar van je eduID bent. Nadat je een passkey hebt toegevoegd, kun je deze gebruiken om mee in te loggen. Ook kun je nog steeds inloggen met een code via e-mail of wachtwoord.',
                name: 'Naam van passkey',
                namePlaceholder: 'bijv. mijn gele Yubikey',
                start: 'Start',
                cancel: 'Annuleren',
                editTitle: 'Passkey bewerken',
                added: 'Je hebt deze passkey toegevoegd op {{date}}',
                update: 'Bewaar',
                test: 'Test',
                testSuccess:
                    'Je hebt je passkey met succes getest voor inloggen.',
                testFailed:
                    'Het testen van je passkey is mislukt. Probeer het opnieuw.',
                delete: 'Passkey verwijderen',
                deleteTitle: 'Passkey verwijderen?',
                deleteInfo:
                    'Weet je zeker dat je de passkey {{name}} wilt verwijderen? De passkey wordt verwijderd uit je eduID en je browser als deze dit ondersteunt, maar wordt niet verwijderd van je YubiKey-apparaat.',
                deleteAction: 'Verwijderen',
                back: 'Terug',
            },
        },
        app: {
            title: 'Bevestig met je eduID-app',
            description: 'Ontvang een melding of scan een QR-code',
            lastLogin: 'Laatste inlog',
            device: 'Apparaat',
            devices: {
                APNS: 'iPhone',
                FCM: 'Android',
                GCM: 'Android',
            },
            deactivate: 'Je eduID-app deactiveren',
            download: 'Download de eduID-app',
        },
    },
    toast: {
        nameUpdated: 'Je naam is bijgewerkt',
        emailConfirmed: 'Je e-mailadres is gewijzigd',
        emailCodeSent: 'Er is een verificatiecode verstuurd naar {{email}}',
        passwordDeleted: 'Je wachtwoord is verwijderd',
        passkeyUpdated: 'Je passkey is hernoemd',
        passkeyDeleted: 'Je passkey is verwijderd',
        passkeyDeletedManual:
            'Verwijder hem ook uit je wachtwoordmanager of apparaatinstellingen, als hij daar nog staat.',
        passkeyTestSuccess: 'Je passkey werkt',
        passkeyTestFailed: 'Het testen van je passkey is mislukt',
        institutionRemoved: 'De instelling is verwijderd',
        institutionPreferred: '{{name}} is nu de bron van je naam',
        serviceDeleted: 'De logingegevens van {{name}} zijn verwijderd',
        accessRevoked: 'De toegang van {{name}} is ingetrokken',
        recoveryChanged: 'Je herstelmethode is gewijzigd',
        appDeactivated: 'De eduID-app is gedeactiveerd',
        controlCodeDeleted: 'Je controlecode is verwijderd',
        welcome: 'Welkom bij eduID',
        welcomeExisting: 'Welkom terug bij eduID',
    },
    errorBoundary: {
        title: 'Er is iets misgegaan',
        info: 'Er is een onverwachte fout opgetreden. Laad de pagina opnieuw om het nog eens te proberen.',
        reload: 'Pagina herladen',
    },
    linkError: {
        retry: 'Opnieuw proberen',
        eppnAlreadyLinked: {
            title: 'Koppeling niet gemaakt!',
            info: 'Je eduID kon niet worden gekoppeld. Het vertrouwde account waarmee je zojuist bent ingelogd, is al aan een ander eduID-account gekoppeld: {{email}}.',
            infoNew:
                'Je kan geen eduID account aanvragen met het vertrouwde account waarmee je zojuist bent ingelogd. Dit instellings-account is al gekoppeld aan een ander eduID account: {{email}}.',
        },
        attributeMissing: {
            title: 'Koppeling niet gemaakt!',
            info: 'Je eduID kon niet worden gekoppeld. Het vertrouwde account waarmee je zojuist bent ingelogd, heeft geen EPPN vrijgegeven.',
            infoNew:
                'Je kan geen eduID account aanvragen met het vertrouwde account waarmee je zojuist bent ingelogd. Dit instellings-account heeft geen EPPN vrijgegeven.',
        },
        subjectAlreadyLinked: {
            title: 'Verificatie mislukt!',
            info: 'Je eduID kon niet worden geverifieerd. Het externe account waarmee je zojuist bent ingelogd, is al aan een ander eduID-account gekoppeld.',
        },
        externalAccountLinkedError: {
            title: 'Verificatie mislukt!',
            info: 'Je eduID kon niet worden geverifieerd. De vertrouwde partij die je hebt gekozen heeft een fout teruggemeld.',
        },
    },
    confirmEmail: {
        confirm: {
            title: 'Bevestig je nieuwe e-mailadres',
            info: 'Bevestig dat dit e-mailadres het nieuwe adres van je eduID is.',
            button: 'Bevestig e-mailadres',
        },
        done: {
            title: 'Je e-mailadres is gewijzigd',
            info: 'Het e-mailadres van je eduID is vanaf nu {{email}}.',
            button: 'Ga naar Mijn eduID',
        },
        failed: {
            title: 'Het e-mailadres is niet gewijzigd',
            info: 'Deze link is niet meer geldig. Vraag de servicedesk van je instelling om een nieuwe link.',
            taken: 'Er bestaat al een eduID met dit e-mailadres.',
        },
    },
    createFromInstitution: {
        title: 'Maak een eduID van je instelling',
        header: 'Je staat op het punt een eduID-account aan te maken dat wordt gekoppeld aan je instellingsaccount.',
        info: 'Als je verder gaat, wordt je gevraagd om in te loggen bij de instelling die je aan je eduID wilt koppelen. Na een succesvolle login kom je hier terug.',
        startFlow: 'Start registratie',
        alreadyHave: 'Heb je al een eduID-account?',
        login: 'Login!',
        disabled:
            'Een eduID aanmaken vanuit je instelling is niet beschikbaar.',
        linkTitle: 'Hallo {{name}}',
        linkInfo:
            'Je bent succesvol ingelogd bij je instelling. Voer nu je persoonlijke email in, dit wordt je eduID email.',
        email: 'Je e-mail',
        emailPlaceholder: 'bijv. gebruiker@gmail.com',
        invalidEmail: 'Ongeldig e-mailadres',
        emailInUse: 'Dit e-mailadres is al in gebruik. Probeer een andere, of',
        emailInUseLink: 'koppel met dit eduID account.',
        emailForbidden:
            'Het aanmaken van een eduID-account met deze email is niet toegestaan, neem contact op met help@eduid.nl als je denkt dat het e-maildomein geldig is.',
        institutionDomainWarning:
            'Het lijkt erop dat je een instellings e-mailadres hebt ingevoerd. Houd er rekening mee dat wanneer je niet meer studeert of werkt bij die instelling, je geen toegang meer hebt tot dat e-mail adres. We raden je aan om je persoonlijke e-mailadres te gebruiken voor eduID.',
        domainNotAllowed:
            'Domeinnaam {{domain}} niet toegestaan. eduID is beperkt om alleen te worden gebruikt door toegestane domeinen.',
        agreeStart: 'Ik ga akkoord met ',
        termsLink: 'de voorwaarden',
        termsUrl: 'https://eduid.nl/gebruiksvoorwaarden/',
        agreeMiddle: ' en ik heb ',
        privacyLink: 'de privacyverklaring',
        privacyUrl: 'https://eduid.nl/privacyverklaring/',
        agreeEnd: ' gelezen.',
        request: 'Vraag je eduID aan',
        verifyTitle: 'Controleer je e-mail',
        verifyInfo: 'Voer de code in die is verstuurd naar',
        codeLabel: 'Verificatiecode',
        wrongCode: 'Onjuiste code. Probeer het opnieuw.',
        resendPrompt: 'Geen e-mail ontvangen? Kijk in je spamfolder, of',
        resend: 'klik om opnieuw te versturen',
        resent: 'Controleer je inbox opnieuw. We hebben nog een e-mail met een code gestuurd.',
        confirm: 'Doorgaan',
        expiredTitle: 'Maximum aantal pogingen bereikt',
        expiredInfo: 'Je hebt het maximale aantal controlepogingen bereikt.',
        back: 'Opnieuw beginnen',
    },
    landing: {
        logoutTitle: 'Je bent uitgelogd',
        logoutStatus:
            'Je kunt opnieuw inloggen met dezelfde of een andere eduID.',
        loginAgain: 'Opnieuw inloggen',
        deleteTitle: 'Jouw eduID is verwijderd',
        deleteStatus:
            'Om het verwijderen van je eduID te voltooien, moet je jouw browser nu afsluiten.',
        registerAgain: 'Opnieuw registreren',
        ratelimitTitle: 'Te veel mislukte pogingen',
        ratelimitStatus:
            'Voor je veiligheid is het account een tijdje geblokkeerd. Probeer het later opnieuw.',
        none: 'Pagina niet gevonden',
    },
    notFound: {
        title: '404 - Pagina niet gevonden',
    },
};

export default nl;
