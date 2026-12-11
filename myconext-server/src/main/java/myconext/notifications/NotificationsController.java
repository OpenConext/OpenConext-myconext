package myconext.notifications;

import myconext.remote.RestClientFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping(value = {"/myconext/api/notifications"})
@EnableConfigurationProperties({NotificationsApiConfiguration.class})
public class NotificationsController {

    private final Map<ClientId, NotificationUser> notificationUserMap;
    private final RestClient restClient;
    private final String baseUrl;

    public NotificationsController(NotificationsApiConfiguration notificationsApiConfiguration) {
        this.baseUrl = notificationsApiConfiguration.getBaseUrl() + "/api/external/notifications";
        this.notificationUserMap = notificationsApiConfiguration.getUsers().stream()
                .collect(Collectors.toMap(NotificationUser::getClientId, Function.identity()));
        this.restClient = RestClientFactory.buildRestClient();
    }

    @GetMapping("/")
    public ResponseEntity<List<Notification>> notifications(@RequestParam(value = "clientId") ClientId clientId) {
        NotificationUser notificationUser = notificationUserMap.get(clientId);
        if (notificationUser == null) {
            throw new IllegalArgumentException("No notifications user configured for " + clientId.getClientId());
        }
        List<Notification> notifications = restClient.get()
                .uri(baseUrl)
                .headers(headers -> headers.setBasicAuth(notificationUser.getClientId().getClientId(), notificationUser.getPassword()))
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });
        return ResponseEntity.ok(notifications);
    }
}
