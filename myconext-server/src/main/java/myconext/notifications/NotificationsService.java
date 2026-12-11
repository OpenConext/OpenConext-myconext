package myconext.notifications;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import lombok.SneakyThrows;
import myconext.remote.RestClientFactory;
import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@EnableConfigurationProperties({NotificationsApiConfiguration.class})
public class NotificationsService {

    private static final Log LOG = LogFactory.getLog(NotificationsService.class);

    //The GUI's store the ids of the notifications dismissed by the user in this cookie, as a JSON array of numbers
    public static final String DISMISSED_NOTIFICATIONS_COOKIE_NAME = "dismissed-notifications";

    private final Map<ClientId, NotificationUser> notificationUserMap;
    private final RestClient restClient;
    private final String baseUrl;
    private final boolean enabled;
    private final Map<ClientId, List<Notification>> mockNotifications;
    private final ObjectMapper objectMapper;

    @SneakyThrows
    public NotificationsService(NotificationsApiConfiguration notificationsApiConfiguration,
                                ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.baseUrl = notificationsApiConfiguration.getBaseUrl() + "/api/external/notifications";
        this.notificationUserMap = notificationsApiConfiguration.getUsers().stream()
                .collect(Collectors.toMap(NotificationUser::getClientId, Function.identity()));
        this.enabled = notificationsApiConfiguration.isEnabled();
        this.restClient = RestClientFactory.buildRestClient();
        TypeReference<List<Notification>> valueTypeRef = new TypeReference<>() {
        };
        this.mockNotifications = Map.of(ClientId.EDUID_LOGIN, objectMapper.readValue(new ClassPathResource("notifications/login.notification.json").getInputStream(),
                        valueTypeRef),
                ClientId.EDUID_MIJN, objectMapper.readValue(new ClassPathResource("notifications/mijn.notification.json").getInputStream(),
                        valueTypeRef));
    }

    public List<Notification> notifications(ClientId clientId) {
        NotificationUser notificationUser = notificationUserMap.get(clientId);
        if (notificationUser == null) {
            throw new IllegalArgumentException("No notifications user configured for " + clientId.getClientId());
        }
        if (!enabled) {
            return mockNotifications.get(clientId);
        }
        return restClient.get()
                .uri(baseUrl)
                .headers(headers -> headers.setBasicAuth(notificationUser.getClientId().getClientId(), notificationUser.getPassword()))
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
    }

    /**
     * The notifications of the client the user has not dismissed yet. The mock notifications that are served
     * when the remote API is not enabled are only meant to be displayed, they are never outstanding. A failing
     * remote API must not block the login, so then there are no outstanding notifications.
     */
    public List<Notification> outstandingNotifications(ClientId clientId, Optional<Cookie> dismissedCookie) {
        if (!enabled) {
            return List.of();
        }
        try {
            List<Notification> notifications = notifications(clientId);
            if (notifications == null || notifications.isEmpty()) {
                return List.of();
            }
            Set<Long> dismissed = dismissedIds(dismissedCookie);
            return notifications.stream().filter(notification -> !dismissed.contains(notification.getId())).toList();
        } catch (RuntimeException e) {
            LOG.warn("Could not fetch notifications for " + clientId.getClientId(), e);
            return List.of();
        }
    }

    private Set<Long> dismissedIds(Optional<Cookie> dismissedCookie) {
        if (dismissedCookie.isEmpty()) {
            return Set.of();
        }
        try {
            //The value is URL encoded by the browser
            String value = URLDecoder.decode(dismissedCookie.get().getValue(), StandardCharsets.UTF_8);
            return new HashSet<>(objectMapper.readValue(value, new TypeReference<List<Long>>() {
            }));
        } catch (Exception e) {
            LOG.debug("Invalid " + DISMISSED_NOTIFICATIONS_COOKIE_NAME + " cookie", e);
            return Set.of();
        }
    }
}
