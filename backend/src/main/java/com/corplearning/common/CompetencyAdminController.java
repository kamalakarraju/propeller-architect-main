package com.corplearning.common;

import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class CompetencyAdminController {

    private final CompetencyAdminService competencyAdminService;

    public CompetencyAdminController(CompetencyAdminService competencyAdminService) {
        this.competencyAdminService = competencyAdminService;
    }

    @GetMapping("/competencies")
    public List<Map<String, Object>> listCompetencies() {
        return competencyAdminService.listCompetencies();
    }

    @PostMapping("/competencies")
    public Map<String, Object> createCompetency(@RequestBody Map<String, Object> body) {
        return competencyAdminService.createCompetency(body);
    }

    @PutMapping("/competencies/{id}")
    public Map<String, Object> updateCompetency(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return competencyAdminService.updateCompetency(id, body);
    }

    @GetMapping("/competency-requirements")
    public List<Map<String, Object>> listRequirements() {
        return competencyAdminService.listRequirements();
    }

    @PostMapping("/competency-requirements")
    public Map<String, Object> saveRequirement(@RequestBody Map<String, Object> body) {
        return competencyAdminService.saveRequirement(body);
    }
}
