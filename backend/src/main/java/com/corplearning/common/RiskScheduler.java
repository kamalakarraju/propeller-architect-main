package com.corplearning.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
@ConditionalOnProperty(name = "corp-learning.risk-scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class RiskScheduler {

    private static final Logger log = LoggerFactory.getLogger(RiskScheduler.class);

    private final RiskEvaluationService riskEvaluationService;
    private final SchedulerRunService schedulerRunService;

    @Value("${corp-learning.risk-scheduler.enabled:true}")
    private boolean enabled;

    public RiskScheduler(RiskEvaluationService riskEvaluationService,
                         SchedulerRunService schedulerRunService) {
        this.riskEvaluationService = riskEvaluationService;
        this.schedulerRunService = schedulerRunService;
    }

    @Scheduled(cron = "${corp-learning.risk-scheduler.cron:0 0 6 * * ?}")
    public void scheduledRiskEvaluation() {
        if (!enabled) return;
        triggerRiskEvaluation();
    }

    public Map<String, Object> triggerRiskEvaluation() {
        return schedulerRunService.runJob("risk-evaluation", () -> {
            Map<String, Object> result = riskEvaluationService.evaluateAll();
            log.info("Scheduled risk evaluation: {}", result);
            return result;
        });
    }
}
