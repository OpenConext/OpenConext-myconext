package myconext.mail;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.mustachejava.DefaultMustacheFactory;
import com.github.mustachejava.MustacheFactory;
import com.github.mustachejava.MustacheResolver;
import com.github.mustachejava.resolver.ClasspathResolver;
import com.github.mustachejava.resolver.FileSystemResolver;
import jakarta.mail.internet.MimeMessage;
import lombok.SneakyThrows;
import myconext.model.ControlCode;
import myconext.model.EmailsSend;
import myconext.model.User;
import myconext.model.UserLogin;
import myconext.remotecreation.UpdateExternalEduID;
import myconext.repository.EmailsSendRepository;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.util.StringUtils;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

public class MailBox {

    private static final Log LOG = LogFactory.getLog(MailBox.class);
    private static final String SANITIZE_NAME = "[^\\p{L} '-]";
    private static final List<String> supportedLanguages = List.of("en", "nl");

    // Optional overlay (symlink to app-customizations/myconext-server), any file here wins over the default template
    private static final String CUSTOMIZATIONS_TEMPLATES = "myCustomizations/mail_templates";

    private final JavaMailSender mailSender;
    private final String mySURFconextURL;
    private final String loginSURFconextURL;
    private final String emailFromDeprovisioning;
    private final String emailFromCode;
    private final String emailFromAppNudge;
    private final String emailFromNewDevice;
    private final String errorEmail;
    private final String supportEmail;
    private final Map<String, Map<String, String>> subjects;

    private final MustacheFactory mustacheFactory;
    private final EmailsSendRepository emailsSendRepository;
    private final long emailSpamThresholdSeconds;
    private final ObjectMapper objectMapper;
    private final String environmentName;

    public MailBox(JavaMailSender mailSender,
                   String emailFromDeprovisioning,
                   String emailFromCode,
                   String emailFromAppNudge,
                   String emailFromNewDevice,
                   String errorEmail,
                   String supportEmail,
                   String mySURFconextURL,
                   String loginSURFconextURL,
                   ObjectMapper objectMapper,
                   Resource mailTemplatesDirectory,
                   EmailsSendRepository emailsSendRepository,
                   long emailSpamThresholdSeconds,
                   String environmentName) throws IOException {
        this.mailSender = mailSender;
        this.emailFromDeprovisioning = emailFromDeprovisioning;
        this.emailFromCode = emailFromCode;
        this.emailFromAppNudge = emailFromAppNudge;
        this.emailFromNewDevice = emailFromNewDevice;
        this.errorEmail = errorEmail;
        this.supportEmail = supportEmail;
        this.mySURFconextURL = mySURFconextURL;
        this.loginSURFconextURL = loginSURFconextURL;
        this.emailsSendRepository = emailsSendRepository;
        this.emailSpamThresholdSeconds = emailSpamThresholdSeconds;
        if (mailTemplatesDirectory.isFile()) {
            LOG.info("Initializing mail templates from file system: " + mailTemplatesDirectory.getFile().getAbsolutePath());
        } else {
            LOG.info("Initializing mail templates from JAR resource: " + mailTemplatesDirectory.getFilename());
        }
        mustacheFactory = new DefaultMustacheFactory(templateResolver(mailTemplatesDirectory));
        ClassPathResource subjectsOverride = new ClassPathResource(CUSTOMIZATIONS_TEMPLATES + "/subjects.json");
        try (InputStream subjectsStream = subjectsOverride.exists() ? subjectsOverride.getInputStream() : inputStream(mailTemplatesDirectory)) {
            this.subjects = objectMapper.readValue(subjectsStream, new TypeReference<>() {
            });
        }
        this.objectMapper = objectMapper;
        this.environmentName = environmentName;
    }

    public void sendOneTimeLoginCode(User user, String code) {
        String title = this.getTitle("one_time_login_code", user);
        Map<String, Object> variables = variables(user, title);
        variables.put("code", code);
        sendMail("one_time_login_code", title, variables, preferredLanguage(user), user.getEmail(), true);
    }

    public void sendOneTimeLoginCodeNewUser(User user, String code) {
        String title = this.getTitle("one_time_login_code_new_user", user);
        Map<String, Object> variables = variables(user, title);
        variables.put("code", code);
        sendMail("one_time_login_code_new_user", title, variables, preferredLanguage(user), user.getEmail(), true);
    }

    public void sendAccountVerificationCreateFromInstitution(User user, String code) {
        this.sendOneTimeLoginCodeNewUser(user, code);
    }

    public void sendAccountVerificationMobileAPI(User user, String hash, String linkUrl) {
        String title = this.getTitle("account_verification", user);
        Map<String, Object> variables = variables(user, title);
        variables.put("hash", hash);
        variables.put("magicLinkUrl", linkUrl);
        sendMail("account_verification", title, variables, preferredLanguage(user), user.getEmail(), true);
    }

    public void sendAccountConfirmation(User user) {
        String title = this.getTitle("account_confirmation", user);
        Map<String, Object> variables = variables(user, title);
        variables.put("mySurfConextURL", mySURFconextURL);
        sendMail("account_confirmation", title, variables, preferredLanguage(user), user.getEmail(), false);
    }

    public void sendInstitutionMailWarning(User user) {
        String title = this.getTitle("institution_mail_warning", user);
        Map<String, Object> variables = variables(user, title);
        variables.put("mySurfConextURL", mySURFconextURL);
        sendMail("institution_mail_warning", title, variables, preferredLanguage(user), user.getEmail(), false, emailFromAppNudge);
    }

    public void sendUserInactivityMail(User user, Map<String, String> localeVariables, boolean firstTwoWarnings) {
        String title = this.getTitle(firstTwoWarnings ? "inactivity_warning_years_ahead" : "inactivity_warning_short_term", user);
        Map<String, Object> variables = variables(user, title);
        variables.put("mySurfConextURL", mySURFconextURL);
        String language = preferredLanguage(user);
        List<String> serviceNames = user.getEduIDS().stream()
                .map(eduID -> eduID.getServices())
                .flatMap(Collection::stream)
                .map(serviceProvider -> serviceProvider.nameByLanguage(language))
                .distinct()
                .toList();
        variables.put("serviceNames", serviceNames);
        variables.put("hasServiceNames", !serviceNames.isEmpty());
        variables.putAll(localeVariables);
        String templateName = firstTwoWarnings ? "inactivity_warning_years_ahead" : "inactivity_warning_short_term";
        sendMail(templateName, title, variables, language, user.getEmail(), false, emailFromDeprovisioning);
    }

    public void sendNudgeAppMail(User user) {
        String title = this.getTitle("nudge_eduid_app", user);
        Map<String, Object> variables = variables(user, title);
        variables.put("mySurfConextURL", mySURFconextURL);
        sendMail("nudge_eduid_app", title, variables, preferredLanguage(user), user.getEmail(), false, emailFromAppNudge);
    }

    public void sendResetPassword(User user, String hash, boolean mobileRequest) {
        String title = this.getTitle("reset_password", user);
        Map<String, Object> variables = variables(user, title);
        variables.put("mySurfConextURL", mobileRequest ? loginSURFconextURL : mySURFconextURL);
        variables.put("mobileContext", mobileRequest ? "client/mobile/" : "");
        variables.put("hash", hash);
        sendMail("reset_password", title, variables, preferredLanguage(user), user.getEmail(), false);
    }

    public void sendAddPasswordOneTimeCode(User user, String code) {
        String title = this.getTitle("add_password_code", user);
        Map<String, Object> variables = variables(user, title);
        variables.put("code", code);
        sendMail("add_password_code", title, variables, preferredLanguage(user), user.getEmail(), false);
    }

    public void sendResetPasswordOneTimeCode(User user, String code) {
        String title = this.getTitle("reset_password_code", user);
        Map<String, Object> variables = variables(user, title);
        variables.put("code", code);
        sendMail("reset_password_code", title, variables, preferredLanguage(user), user.getEmail(), false);
    }

    public void sendAddPassword(User user, String hash, boolean mobileRequest) {
        String title = this.getTitle("add_password", user);
        Map<String, Object> variables = variables(user, title);
        variables.put("mySurfConextURL", mobileRequest ? loginSURFconextURL : mySURFconextURL);
        variables.put("mobileContext", mobileRequest ? "client/mobile/" : "");
        variables.put("hash", hash);
        sendMail("add_password", title, variables, preferredLanguage(user), user.getEmail(), false);
    }

    public void sendNewDevice(User user, UserLogin userLogin) {
        String title = this.getTitle("new_device", user);
        Map<String, Object> variables = variables(user, title);
        variables.put("mySurfConextURL", mySURFconextURL);
        variables.put("ipAddress", userLogin.getLookupAddress());
        variables.put("ipLocation", userLogin.getIpLocation());
        sendMail("new_device", title, variables, preferredLanguage(user), user.getEmail(), false, emailFromNewDevice);
    }

    public void sendChangeEmailOneTimeCode(User user, String newMail, String code) {
        String title = this.getTitle("change_email_code", user);
        Map<String, Object> variables = variables(user, title);
        variables.put("code", code);
        sendMail("change_email_code", title, variables, preferredLanguage(user), newMail, false);
    }

    public void sendUpdateEmail(User user, String newMail, String hash, boolean mobileRequest) {
        String title = this.getTitle("update_email", user);
        Map<String, Object> variables = variables(user, title);
        variables.put("mySurfConextURL", mobileRequest ? loginSURFconextURL : mySURFconextURL);
        variables.put("mobileContext", mobileRequest ? "client/mobile/" : "");
        variables.put("hash", hash);
        sendMail("update_email", title, variables, preferredLanguage(user), newMail, false);
    }

    public void sendServiceDeskUpdateEmail(User user, String newMail, String hash) {
        String title = this.getTitle("service_desk_update_email", user);
        Map<String, Object> variables = variables(user, title);
        variables.put("mySurfConextURL", mySURFconextURL);
        variables.put("hash", hash);
        sendMail("service_desk_update_email", title, variables, preferredLanguage(user), newMail, false);
    }

    public void sendUpdateConfirmationEmail(User user, String oldEmail, String newEmail, boolean mobileRequest) {
        String title = this.getTitle("confirmation_update_email", user);
        Map<String, Object> variables = variables(user, title);
        variables.put("oldEmail", oldEmail);
        variables.put("newEmail", newEmail);
        variables.put("mySurfConextURL", mobileRequest ? loginSURFconextURL : mySURFconextURL);
        variables.put("mobileContext", mobileRequest ? "client/mobile/" : "");
        sendMail("confirmation_update_email", title, variables, preferredLanguage(user), oldEmail, false);
        sendMail("confirmation_update_email", title, variables, preferredLanguage(user), newEmail, false);
    }

    public void sendVerificationCode(User user, String verificationCode) {
        String title = this.getTitle("verification_code", user);
        Map<String, Object> variables = variables(user, title);
        variables.put("mySurfConextURL", mySURFconextURL);
        variables.put("verificationCode", verificationCode);
        sendMail("verification_code", title, variables, preferredLanguage(user), user.getEmail(), true);
    }

    public void sendServiceDeskControlCode(User user, ControlCode controlCode) {
        String title = this.getTitle("service_desk_control_code", user);
        Map<String, Object> variables = variables(user, title);
        variables.put("mySurfConextURL", mySURFconextURL);
        variables.put("controlCode", controlCode);
        sendMail("service_desk_control_code", title, variables, preferredLanguage(user), user.getEmail(), true);
    }

    public void sendLinkedAccountAddedEduID(User user, String institutionName) {
        String title = this.getTitle("linked_account_added_eduid", user);
        Map<String, Object> variables = variables(user, title);
        variables.put("institutionName", institutionName);
        variables.put("mySurfConextURL", mySURFconextURL);
        sendMail("linked_account_added_eduid", title, variables, preferredLanguage(user), user.getEmail(), false);
    }

    public void sendLinkedAccountAddedInstitution(User user, String institutionName, String institutionEmail) {
        String title = this.getTitle("linked_account_added_institution", user);
        Map<String, Object> variables = variables(user, title);
        variables.put("institutionName", institutionName);
        sendMail("linked_account_added_institution", title, variables, preferredLanguage(user), institutionEmail, false);
    }

    public void sendUserValidated(User user, UpdateExternalEduID externalEduID, String source) {
        String title = this.getTitle("account_validated", user);
        Map<String, Object> variables = variables(user, title);
        variables.put("mySurfConextURL", mySURFconextURL);
        variables.put("dateOfBirth", externalEduID.getDateOfBirth());
        variables.put("source", source);
        variables.put("firstName", externalEduID.getFirstName());
        sendMail("account_validated", title, variables, preferredLanguage(user), user.getEmail(), false);
    }

    @SneakyThrows
    public void sendErrorMail(Map<String, Object> json, User user) {
        String title = this.getTitle("error_email", user);
        Map<String, Object> variables = variables(user, title);
        variables.put("mySurfConextURL", mySURFconextURL);
        variables.put("json", objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(json));
        sendMail("error_email", title, variables, preferredLanguage(user), errorEmail, false);
    }

    public void sendFeedbackMail(User user, String message, String url, byte[] screenshotBytes, String screenshotName) {
        String title = "eduID feedback";
        if (StringUtils.hasText(this.environmentName)) {
            title = String.format("[%s environment] %s", this.environmentName.toUpperCase(), title);
        }
        Map<String, Object> variables = variables(user, title);
        variables.put("email", user.getEmail());
        variables.put("message", message);
        variables.put("url", url);
        variables.put("date", java.time.LocalDate.now().toString());
        variables.put("environment", this.environmentName);
        MailAttachment attachment = screenshotBytes != null && screenshotBytes.length > 0 ?
                new MailAttachment(StringUtils.hasText(screenshotName) ? screenshotName : "feedback.png", screenshotBytes, "image/png") : null;
        sendMail("feedback", title, variables, "en", supportEmail, false, null, attachment);
    }

    private Map<String, Object> variables(User user, String title) {
        Map<String, Object> variables = new HashMap<>();
        variables.put("title", title);
        String fullName = user.getDerivedGivenName() + " " + user.getDerivedFamilyName();
        String fullNameSanitized = fullName.replaceAll(SANITIZE_NAME, "");
        variables.put("name", fullNameSanitized);
        return variables;
    }

    @SneakyThrows
    private void sendMail(String templateName, String subject, Map<String, Object> variables, String language, String to, boolean checkSpam) {
        this.sendMail(templateName, subject, variables, language, to, checkSpam, null);
    }

    @SneakyThrows
    private void sendMail(String templateName, String subject, Map<String, Object> variables, String language, String to, boolean checkSpam, String email) {
        this.sendMail(templateName, subject, variables, language, to, checkSpam, email, null);
    }

    private void sendMail(String templateName, String subject, Map<String, Object> variables, String language, String to, boolean checkSpam, String email, MailAttachment attachment) {
        LOG.info(String.format("Send %s email to %s", templateName, to));
        if (checkSpam) {
            Optional<EmailsSend> byEmail = emailsSendRepository.findByEmail(to);
            if (byEmail.isPresent() && byEmail.get().getSendAt().toInstant().isAfter(Instant.now().minus(emailSpamThresholdSeconds, ChronoUnit.SECONDS))) {
                throw new IllegalArgumentException(String.format("Not sending email to %s because email was already send at %s", to, byEmail.get().getSendAt()));
            }
        }

        String html = this.mailTemplate(String.format("%s_%s.html", templateName, language), variables);
        String text = this.mailTemplate(String.format("%s_%s.txt", templateName, language), variables);

        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true);
            helper.setSubject(subject);
            helper.setTo(to);
            setText(html, text, helper);
            if (attachment != null) {
                helper.addAttachment(attachment.name(), new ByteArrayResource(attachment.content()), attachment.contentType());
            }
            helper.setFrom(email != null && !email.isBlank() ? email : emailFromCode);
            doSendMail(mimeMessage);
        } catch (Exception e) {
            LOG.error("Error sending mail to " + to, e);
            //We don't want to stop batch mailings
        }
    }

    protected void setText(String html, String text, MimeMessageHelper helper) throws jakarta.mail.MessagingException {
        helper.setText(text, html);
    }

    protected void doSendMail(MimeMessage message) {
        new Thread(() -> mailSender.send(message)).start();
    }

    @SneakyThrows
    private String mailTemplate(String name, Map<String, Object> context) {
        return mustacheFactory.compile(name).execute(new StringWriter(), context).toString();
    }

    private String getTitle(String templateName, User user) {
        String title = this.subjects.get(templateName).get(preferredLanguage(user));
        if (StringUtils.hasText(this.environmentName)) {
            return String.format("[%s environment] %s", this.environmentName.toUpperCase(), title);
        }
        return title;
    }

    private String preferredLanguage(User user) {
        String preferredLanguage = user.getPreferredLanguage();
        String localeLanguage = StringUtils.hasText(preferredLanguage) ? preferredLanguage.toLowerCase(Locale.ROOT) : LocaleContextHolder.getLocale().getLanguage();
        return (StringUtils.hasText(localeLanguage) && supportedLanguages.contains(localeLanguage)) ? localeLanguage.toLowerCase(Locale.ROOT) : "en";
    }

    private static MustacheResolver templateResolver(Resource mailTemplatesDirectory) throws IOException {
        MustacheResolver defaults = mailTemplatesDirectory.isFile() ?
                new FileSystemResolver(mailTemplatesDirectory.getFile()) :
                new ClasspathResolver(mailTemplatesDirectory.getFilename());
        return resourceName -> templateReader(defaults, resourceName);
    }

    private static Reader templateReader(MustacheResolver defaults, String resourceName) {
        InputStream override = MailBox.class.getClassLoader()
                .getResourceAsStream(CUSTOMIZATIONS_TEMPLATES + "/" + resourceName);
        if (override != null) {
            return new InputStreamReader(override, StandardCharsets.UTF_8);
        }
        return defaults.getReader(resourceName);
    }

    @SneakyThrows
    private InputStream inputStream(Resource mailTemplatesDirectory) {
        if (mailTemplatesDirectory.isFile()) {
            FilenameFilter filter = (dir, fileName) -> "subjects.json".equals(fileName);
            File[] files = mailTemplatesDirectory.getFile().listFiles(filter);
            assert files != null;
            File file = files[0];
            return new FileInputStream(file);
        } else {
            return new ClassPathResource(mailTemplatesDirectory.getFilename() + "/" + "subjects.json").getInputStream();
        }
    }


    private record MailAttachment(String name, byte[] content, String contentType) {
    }

}
