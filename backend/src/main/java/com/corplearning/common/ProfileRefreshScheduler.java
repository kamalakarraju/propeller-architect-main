package com.corplearning.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@ConditionalOnProperty(name = "corp-learning.profile-refresh.enabled", havingValue = "true")
public class ProfileRefreshScheduler {

    private static final Logger log = LoggerFactory.getLogger(ProfileRefreshScheduler.class);

    private final EmployeeRepository employeeRepository;
    private final ProfileService profileService;
    private final RiskEvaluationService riskEvaluationService;
    private final SchedulerRunService schedulerRunService;

    @Value("${corp-learning.risk-scheduler.chain-after-profile-refresh:false}")
    private boolean chainRiskAfterRefresh;

    public ProfileRefreshScheduler(EmployeeRepository employeeRepository,
                                   ProfileService profileService,
                                   RiskEvaluationService riskEvaluationService,
                                   SchedulerRunService schedulerRunService) {
        this.employeeRepository = employeeRepository;
        this.profileService = profileService;
        this.riskEvaluationService = riskEvaluationService;
        this.schedulerRunService = schedulerRunService;
    }

    @Scheduled(cron = "${corp-learning.profile-refresh.cron:0 0 5 * * ?}")
    public void scheduledProfileRefresh() {
        triggerProfileRefresh();
    }

    public Map<String, Object> triggerProfileRefresh() {
        return schedulerRunService.runJob("profile-refresh", () -> {
            int refreshed = 0;
            for (Employee employee : employeeRepository.findByStatus(EmployeeStatus.ACTIVE)) {
                profileService.refreshProfile(employee.getId());
                refreshed++;
            }
            Map<String, Object> result = new java.util.LinkedHashMap<>();
            result.put("profilesRefreshed", refreshed);
            if (chainRiskAfterRefresh) {
                Map<String, Object> risk = riskEvaluationService.evaluateAll();
                result.put("riskEvaluation", risk);
                result.put("chainedRisk", true);
            }
            log.info("Profile refresh completed: {}", result);
            return result;
        });
    }
}
