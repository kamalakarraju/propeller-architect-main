package com.corplearning.common;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class CompetencyAdminService {

    private final CompetencyRepository competencyRepository;
    private final RoleCompetencyRequirementRepository requirementRepository;
    private final AuditService auditService;

    public CompetencyAdminService(CompetencyRepository competencyRepository,
                                    RoleCompetencyRequirementRepository requirementRepository,
                                    AuditService auditService) {
        this.competencyRepository = competencyRepository;
        this.requirementRepository = requirementRepository;
        this.auditService = auditService;
    }

    public List<Map<String, Object>> listCompetencies() {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Competency c : competencyRepository.findAll()) {
            rows.add(toCompetencyMap(c));
        }
        rows.sort(Comparator.comparing(m -> m.get("code").toString()));
        return rows;
    }

    @Transactional
    public Map<String, Object> createCompetency(Map<String, Object> body) {
        String code = String.valueOf(body.get("code")).trim().toUpperCase();
        if (competencyRepository.findByCode(code).isPresent()) {
            throw new IllegalArgumentException("Competency code already exists: " + code);
        }
        Competency c = new Competency();
        c.setCode(code);
        c.setName(String.valueOf(body.get("name")).trim());
        c.setMaxLevel(parseLevel(body.getOrDefault("maxLevel", 5), 5));
        Competency saved = competencyRepository.save(c);
        auditService.log("COMPETENCY_CREATED", "Competency", saved.getCode(),
                Map.of("name", saved.getName(), "maxLevel", saved.getMaxLevel()));
        return toCompetencyMap(saved);
    }

    @Transactional
    public Map<String, Object> updateCompetency(Long id, Map<String, Object> body) {
        Competency c = competencyRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Competency not found"));
        if (body.containsKey("name")) c.setName(String.valueOf(body.get("name")).trim());
        if (body.containsKey("maxLevel")) c.setMaxLevel(parseLevel(body.get("maxLevel"), c.getMaxLevel()));
        Competency saved = competencyRepository.save(c);
        auditService.log("COMPETENCY_UPDATED", "Competency", saved.getCode(), Map.of());
        return toCompetencyMap(saved);
    }

    public List<Map<String, Object>> listRequirements() {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (RoleCompetencyRequirement r : requirementRepository.findAll()) {
            rows.add(toRequirementMap(r));
        }
        return rows;
    }

    @Transactional
    public Map<String, Object> saveRequirement(Map<String, Object> body) {
        String roleId = String.valueOf(body.get("roleId")).trim();
        Long competencyId = Long.parseLong(body.get("competencyId").toString());
        int requiredLevel = parseLevel(body.get("requiredLevel"), 1);
        if (requiredLevel < 1 || requiredLevel > 5) {
            throw new IllegalArgumentException("Required level must be L1–L5");
        }
        competencyRepository.findById(competencyId)
                .orElseThrow(() -> new IllegalArgumentException("Competency not found"));
        RoleCompetencyRequirement req = requirementRepository
                .findByRoleIdAndCompetencyId(roleId, competencyId)
                .orElse(new RoleCompetencyRequirement());
        req.setRoleId(roleId);
        req.setCompetencyId(competencyId);
        req.setRequiredLevel(requiredLevel);
        RoleCompetencyRequirement saved = requirementRepository.save(req);
        auditService.log("COMPETENCY_REQUIREMENT_SAVED", "RoleCompetencyRequirement",
                roleId + ":" + competencyId, Map.of("requiredLevel", requiredLevel));
        return toRequirementMap(saved);
    }

    private Map<String, Object> toCompetencyMap(Competency c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("code", c.getCode());
        m.put("name", c.getName());
        m.put("maxLevel", c.getMaxLevel());
        return m;
    }

    private Map<String, Object> toRequirementMap(RoleCompetencyRequirement r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("roleId", r.getRoleId());
        m.put("competencyId", r.getCompetencyId());
        m.put("requiredLevel", r.getRequiredLevel());
        m.put("targetDate", r.getTargetDate());
        competencyRepository.findById(r.getCompetencyId()).ifPresent(c -> {
            m.put("competencyCode", c.getCode());
            m.put("competencyName", c.getName());
        });
        return m;
    }

    private static int parseLevel(Object value, int defaultVal) {
        if (value == null) return defaultVal;
        return Integer.parseInt(value.toString());
    }
}
