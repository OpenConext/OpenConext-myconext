package myconext.notifications;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping(value = {"/myconext/api/notifications"})
public class NotificationsController {

    private final NotificationsService notificationsService;

    public NotificationsController(NotificationsService notificationsService) {
        this.notificationsService = notificationsService;
    }

    @GetMapping("/")
    public ResponseEntity<List<Notification>> notifications(@RequestParam(value = "clientId") ClientId clientId) {
        return ResponseEntity.ok(notificationsService.notifications(clientId));
    }
}
