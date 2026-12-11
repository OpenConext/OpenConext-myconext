package myconext.notifications;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "notifications-configuration")
@Getter
@Setter
public class NotificationsApiConfiguration {

    private String baseUrl;

    private boolean enabled;

    private List<NotificationUser> users;

}
