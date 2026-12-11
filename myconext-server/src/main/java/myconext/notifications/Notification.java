package myconext.notifications;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
public class Notification {

    private Long id;

    private Instant startAt;

    private Instant endsAt;

    private String creator;

    private String text;

    private String format;

    private NotificationType notificationType = NotificationType.INFO;
}
