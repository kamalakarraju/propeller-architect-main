package com.corplearning.common;

import com.corplearning.common.RiskRuleEntity;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1")
public class RiskController {

    private final RiskEvaluationService evaluationService;
    private final RiskRuleService ruleService;
    private final TrainerCohortService trainerCohortService;

    public RiskController(RiskEvaluationService evaluationService,
                          RiskRuleService ruleService,
                          TrainerCohortService trainerCohortService) {
        this.evaluationService = evaluationService;
        this.ruleService = ruleService;
        this.trainerCohortService = trainerCohortService;
    }

    @GetMapping("/rules")
    public List<RiskRuleEntity> listRules() {
        return ruleService.listAll();
    }

    @PostMapping("/rules")
    public RiskRuleEntity createRule(@RequestBody Map<String, String> body) {
        String definitionJson = body.get("definitionJson");
        if (definitionJson == null || definitionJson.isBlank()) {
            definitionJson = RuleDefinitionBuilder.build(
                    body.get("ruleId"),
                    body.getOrDefault("severity", "MEDIUM"),
                    body.get("metric"),
                    body.get("operator"),
                    Double.parseDouble(body.get("value")),
                    body.get("scope"),
                    body.getOrDefault("alertRole", "ld_admin"),
                    body.getOrDefault("interventionType", "remedial_training")
            );
        }
        return ruleService.saveDraft(
                body.get("ruleId"),
                body.get("name"),
                body.getOrDefault("severity", "MEDIUM"),
                definitionJson
        );
    }

    @PostMapping("/rules/{id}/activate")
    public RiskRuleEntity activate(@PathVariable Long id) {
        return ruleService.activate(id);
    }

    @PutMapping("/rules/{id}")
    public RiskRuleEntity updateRule(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return ruleService.updateRule(id, body);
    }

    @PostMapping(value = "/rules/import-yaml", consumes = org.springframework.http.MediaType.TEXT_PLAIN_VALUE)
    public RiskRuleEntity importYaml(@RequestBody String yamlContent) {
        return ruleService.importYaml(yamlContent);
    }

    @PostMapping("/rules/dry-run")
    public List<Map<String, Object>> dryRun(@RequestBody Map<String, Object> body) {
        String def = (String) body.get("definitionJson");
        @SuppressWarnings("unchecked")
        List<Number> ids = (List<Number>) body.get("employeeIds");
        List<Long> employeeIds = ids.stream().map(Number::longValue).collect(Collectors.toList());
        return evaluationService.dryRun(def, employeeIds);
    }

    @PostMapping("/risk/evaluate")
    public Map<String, Object> evaluate() {
        return evaluationService.evaluateAll();
    }

    @GetMapping("/risk/at-risk")
    public List<Map<String, Object>> atRisk(HttpServletRequest request,
                                              @RequestParam(required = false) String department) {
        UserRole role = RequestContext.role(request);
        if (role == UserRole.TRAINER) {
            department = trainerCohortService.resolveDepartment(request);
        }
        return evaluationService.listAtRisk(department);
    }
}

