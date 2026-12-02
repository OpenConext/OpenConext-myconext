package myconext.validation;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.SneakyThrows;
import org.springframework.core.io.ClassPathResource;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

public class PasswordStrength {

    //OWASP ASVS V6.2.1: no password shorter than 8 characters
    public static final int MIN_PASSWORD_LENGTH = 8;
    //OWASP ASVS V6.2.9: at least 64 characters must be permitted
    public static final int MAX_PASSWORD_LENGTH = 128;

    private static final String DENIED_WORDS_RESOURCE = "deny-allow/password-denylist.json";
    private static final String COMMON_PASSWORDS_RESOURCE = "deny-allow/common-passwords-top5000.json";

    private final Set<String> deniedWords;
    private final Set<String> commonPasswords;

    public PasswordStrength(ObjectMapper objectMapper) {
        this.deniedWords = readWordList(objectMapper, DENIED_WORDS_RESOURCE);
        this.commonPasswords = readWordList(objectMapper, COMMON_PASSWORDS_RESOURCE);
    }

    @SneakyThrows
    private Set<String> readWordList(ObjectMapper objectMapper, String resource) {
        List<String> words = objectMapper.readValue(new ClassPathResource(resource).getInputStream(), new TypeReference<>() {
        });
        return words.stream()
                .map(word -> word.toLowerCase(Locale.ROOT))
                .collect(Collectors.toUnmodifiableSet());
    }

    public boolean strongEnough(String password) {
        if (password == null) {
            return false;
        }
        return characterLength(password) >= MIN_PASSWORD_LENGTH
                && !containsDeniedWord(password)
                && !isCommonPassword(password);
    }

    public boolean tooLong(String password) {
        return password != null && characterLength(password) > MAX_PASSWORD_LENGTH;
    }

    private int characterLength(String password) {
        return password.codePointCount(0, password.length());
    }

    //OWASP ASVS V6.2.11: block passwords containing a context-specific word
    private boolean containsDeniedWord(String password) {
        String normalizedPassword = password.toLowerCase(Locale.ROOT);
        return deniedWords.stream().anyMatch(normalizedPassword::contains);
    }

    //OWASP ASVS V6.2.4: block the top common passwords that satisfy this policy
    private boolean isCommonPassword(String password) {
        return commonPasswords.contains(password.toLowerCase(Locale.ROOT));
    }

}
