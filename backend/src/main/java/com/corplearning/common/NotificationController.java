package com.corplearning.common;

import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping
    public List<Map<String, Object>> list(HttpServletRequest request,
                                          @RequestParam(defaultValue = "false") boolean unreadOnly) {
        UserRole role = (UserRole) request.getAttribute("userRole");
        return notificationService.listForRole(role, unreadOnly);
    }

    @GetMapping("/unread-count")
    public Map<String, Long> unreadCount(HttpServletRequest request) {
        UserRole role = (UserRole) request.getAttribute("userRole");
        return Map.of("count", notificationService.unreadCount(role));
    }

    @PatchMapping("/{id}/read")
    public Map<String, String> markRead(@PathVariable Long id) {
        notificationService.markRead(id);
        return Map.of("status", "read");
    }
}
