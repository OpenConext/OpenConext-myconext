package myconext.tiqr;

import lombok.Getter;
import lombok.Setter;
import tiqr.org.push.APNSConfiguration;
import tiqr.org.push.GCMConfiguration;

@Getter
@Setter
public class TiqrConfiguration {

    private String encryptionSecret;
    private String baseUrl;
    private String displayName;
    private String identifier;
    private String version;
    private String logoUrl;
    private String infoUrl;
    private boolean pushNotificationsEnabled;
    private String eduIdAppBaseUrl;
    private int rateLimitThreshold = 5;
    private int rateLimitResetMinutes = 30;
    private int smsRateLimitThreshold = 5;
    private int smsRateLimitResetMinutes = 1440;
    private int smsSendingDelayInMillis = 2500;
    // Limits on verifying tiqr responses, see tiqr.org.VerificationPolicy
    private int maxAttemptsPerAuthentication = 3;
    private int authenticationTimeToLiveMinutes = 5;
    private int freeConsecutiveFailures = 3;
    private int initialBlockMinutes = 1;
    private int maxBlockMinutes = 1440;
    private int maxConsecutiveFailures = 100;


    private APNSConfiguration apns;
    private GCMConfiguration gcm;

}
