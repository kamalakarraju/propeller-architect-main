package com.corplearning.common;

import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/profiles")
public class ProfileController {

    private final ProfileService profileService;
    private final EmployeeRepository employeeRepository;
    private final InterventionService interventionService;
    private final AtRiskClassificationRepository classificationRepository;
    private final ProfileAccessService profileAccessService;

    public ProfileController(ProfileService profileService,
                               EmployeeRepository employeeRepository,
                               InterventionService interventionService,
                               AtRiskClassificationRepository classificationRepository,
                               ProfileAccessService profileAccessService) {
        this.profileService = profileService;
        this.employeeRepository = employeeRepository;
        this.interventionService = interventionService;
        this.classificationRepository = classificationRepository;
        this.profileAccessService = profileAccessService;
    }

    @GetMapping
    public List<Map<String, Object>> list(HttpServletRequest request) {
        UserRole role = RequestContext.role(request);
        return employeeRepository.findAll().stream()
                .map(e -> profileService.getProfileView(e.getId(), role))
                .collect(Collectors.toList());
    }

    @GetMapping("/me")
    public Map<String, Object> self(@RequestParam String employeeNumber, HttpServletRequest request) {
        UserRole role = RequestContext.role(request);
        if (role == UserRole.EMPLOYEE) {
            String allowed = RequestContext.employeeNumber(request);
            if (allowed != null && !allowed.equals(employeeNumber)) {
                throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.FORBIDDEN, "Access denied");
            }
        }
        Employee employee = employeeRepository.findByEmployeeNumber(employeeNumber)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found"));
        Map<String, Object> view = new LinkedHashMap<>(profileService.getProfileView(employee.getId(), role));
        classificationRepository.findById(employee.getId()).ifPresent(c -> {
            view.put("riskLevel", c.getRiskLevel());
            view.put("recommendedActions", c.getRecommendedActionsJson());
        });
        view.put("interventions", interventionService.listByEmployee(employee.getId()));
        return view;
    }

    @GetMapping("/me/history")
    public Map<String, Object> selfHistory(@RequestParam String employeeNumber, HttpServletRequest request) {
        if (RequestContext.role(request) == UserRole.EMPLOYEE) {
            String allowed = RequestContext.employeeNumber(request);
            if (allowed != null && !allowed.equals(employeeNumber)) {
                throw new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.FORBIDDEN, "Access denied");
            }
        }
        Employee employee = employeeRepository.findByEmployeeNumber(employeeNumber)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found"));
        return profileService.getLearningHistory(employee.getId());
    }

    @GetMapping("/{employeeId}/history")
    public Map<String, Object> employeeHistory(@PathVariable Long employeeId, HttpServletRequest request) {
        profileAccessService.assertCanViewEmployee(request, employeeId);
        return profileService.getLearningHistory(employeeId);
    }

    @GetMapping("/{employeeId}")
    public Map<String, Object> get(@PathVariable Long employeeId, HttpServletRequest request) {
        profileAccessService.assertCanViewEmployee(request, employeeId);
        return profileService.getProfileView(employeeId, RequestContext.role(request));
    }

    @PostMapping("/{employeeId}/refresh")
    public Map<String, Object> refresh(@PathVariable Long employeeId, HttpServletRequest request) {
        profileAccessService.assertCanViewEmployee(request, employeeId);
        profileService.refreshProfile(employeeId);
        return profileService.getProfileView(employeeId, RequestContext.role(request));
    }
}
