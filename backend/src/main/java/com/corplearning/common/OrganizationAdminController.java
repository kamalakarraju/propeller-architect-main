package com.corplearning.common;

import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class OrganizationAdminController {

    private final OrganizationAdminService organizationAdminService;

    public OrganizationAdminController(OrganizationAdminService organizationAdminService) {
        this.organizationAdminService = organizationAdminService;
    }

    @GetMapping("/employees")
    public List<Map<String, Object>> listEmployees() {
        return organizationAdminService.listEmployees();
    }

    @PostMapping("/employees")
    public Map<String, Object> createEmployee(@RequestBody Map<String, String> body) {
        return organizationAdminService.createEmployee(body);
    }

    @PutMapping("/employees/{id}")
    public Map<String, Object> updateEmployee(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return organizationAdminService.updateEmployee(id, body);
    }

    @GetMapping("/departments")
    public List<Map<String, Object>> listDepartments() {
        return organizationAdminService.listDepartments();
    }

    @PostMapping("/departments")
    public Map<String, Object> createDepartment(@RequestBody Map<String, String> body) {
        return organizationAdminService.createDepartment(body);
    }

    @PutMapping("/departments/{id}")
    public Map<String, Object> updateDepartment(@PathVariable Long id, @RequestBody Map<String, String> body) {
        return organizationAdminService.updateDepartment(id, body);
    }
}
