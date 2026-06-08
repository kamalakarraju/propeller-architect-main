package com.corplearning.common;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final EmailDeliveryService emailDeliveryService;

    public NotificationService(NotificationRepository notificationRepository,
                               EmailDeliveryService emailDeliveryService) {
        this.notificationRepository = notificationRepository;
        this.emailDeliveryService = emailDeliveryService;
    }

    @Transactional
    public void notifyRole(UserRole role, String type, String title, String message,
                           String entityType, String entityId) {
        NotificationEntity n = new NotificationEntity();
        n.setRecipientRole(role.name());
        n.setNotificationType(type);
        n.setTitle(title);
        n.setMessage(message != null ? message : "");
        n.setEntityType(entityType);
        n.setEntityId(entityId);
        n.setReadFlag(false);
        notificationRepository.save(n);
        if ("AT_RISK_BATCH".equals(type) || type.contains("CRITICAL")) {
            emailDeliveryService.send("alerts@" + role.name().toLowerCase() + ".local", title, message);
        }
    }

    public void notifyAtRiskBatch(int atRiskCount) {
        if (atRiskCount > 0) {
            notifyRole(UserRole.LND_ADMIN, "AT_RISK_BATCH",
                    "At-risk learners updated",
                    atRiskCount + " employee(s) currently classified as at-risk. Review the queue.",
                    "RiskRun", "BATCH");
            notifyRole(UserRole.TRAINER, "AT_RISK_BATCH",
                    "Cohort risk update",
                    "New at-risk flags may affect your Operations cohort.",
                    "RiskRun", "BATCH");
        }
    }

    public List<Map<String, Object>> listForRole(UserRole role, boolean unreadOnly) {
        List<NotificationEntity> list = unreadOnly
                ? notificationRepository.findByRecipientRoleAndReadFlagOrderByCreatedAtDesc(role.name(), false)
                : notificationRepository.findByRecipientRoleOrderByCreatedAtDesc(role.name());
        List<Map<String, Object>> rows = new ArrayList<>();
        for (NotificationEntity n : list) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", n.getId());
            row.put("type", n.getNotificationType());
            row.put("title", n.getTitle());
            row.put("message", n.getMessage());
            row.put("entityType", n.getEntityType());
            row.put("entityId", n.getEntityId());
            row.put("read", n.isReadFlag());
            row.put("createdAt", n.getCreatedAt());
            rows.add(row);
        }
        return rows;
    }

    @Transactional
    public void markRead(Long id) {
        notificationRepository.findById(id).ifPresent(n -> {
            n.setReadFlag(true);
            notificationRepository.save(n);
        });
    }

    public long unreadCount(UserRole role) {
        return notificationRepository.countByRecipientRoleAndReadFlag(role.name(), false);
    }
}
