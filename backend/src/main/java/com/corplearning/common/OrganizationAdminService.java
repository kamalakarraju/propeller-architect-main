package com.corplearning.common;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class OrganizationAdminService {

    private final EmployeeRepository employeeRepository;
    private final DepartmentRepository departmentRepository;
    private final AuditService auditService;

    public OrganizationAdminService(EmployeeRepository employeeRepository,
                                    DepartmentRepository departmentRepository,
                                    AuditService auditService) {
        this.employeeRepository = employeeRepository;
        this.departmentRepository = departmentRepository;
        this.auditService = auditService;
    }

    public List<Map<String, Object>> listEmployees() {
        return employeeRepository.findAll().stream()
                .map(this::toEmployeeView)
                .collect(Collectors.toList());
    }

    @Transactional
    public Map<String, Object> createEmployee(Map<String, String> body) {
        String employeeNumber = required(body, "employeeNumber");
        if (employeeRepository.findByEmployeeNumber(employeeNumber).isPresent()) {
            throw new IllegalArgumentException("Employee number already exists: " + employeeNumber);
        }
        Employee employee = new Employee();
        employee.setEmployeeNumber(employeeNumber);
        employee.setFullName(required(body, "fullName"));
        employee.setDepartment(body.getOrDefault("department", ""));
        employee.setRoleId(body.getOrDefault("roleId", "GENERAL"));
        employee.setStatus(parseStatus(body.getOrDefault("status", "ACTIVE")));
        Employee saved = employeeRepository.save(employee);
        auditService.log("EMPLOYEE_CREATED", "Employee", saved.getEmployeeNumber(),
                Map.of("fullName", saved.getFullName(), "department", saved.getDepartment()));
        return toEmployeeView(saved);
    }

    @Transactional
    public Map<String, Object> updateEmployee(Long id, Map<String, String> body) {
        Employee employee = employeeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Employee not found"));
        if (body.containsKey("employeeNumber")) {
            String num = body.get("employeeNumber");
            employeeRepository.findByEmployeeNumber(num)
                    .filter(e -> !e.getId().equals(id))
                    .ifPresent(e -> {
                        throw new IllegalArgumentException("Employee number already exists: " + num);
                    });
            employee.setEmployeeNumber(num);
        }
        if (body.containsKey("fullName")) {
            employee.setFullName(body.get("fullName"));
        }
        if (body.containsKey("department")) {
            employee.setDepartment(body.get("department"));
        }
        if (body.containsKey("roleId")) {
            employee.setRoleId(body.get("roleId"));
        }
        if (body.containsKey("status")) {
            employee.setStatus(parseStatus(body.get("status")));
        }
        Employee saved = employeeRepository.save(employee);
        auditService.log("EMPLOYEE_UPDATED", "Employee", saved.getEmployeeNumber(),
                Map.of("fullName", saved.getFullName(), "department", saved.getDepartment()));
        return toEmployeeView(saved);
    }

    public List<Map<String, Object>> listDepartments() {
        return departmentRepository.findAll().stream()
                .map(this::toDepartmentView)
                .collect(Collectors.toList());
    }

    @Transactional
    public Map<String, Object> createDepartment(Map<String, String> body) {
        String code = required(body, "code");
        String name = required(body, "name");
        if (departmentRepository.findByCode(code).isPresent()) {
            throw new IllegalArgumentException("Department code already exists: " + code);
        }
        if (departmentRepository.findByName(name).isPresent()) {
            throw new IllegalArgumentException("Department name already exists: " + name);
        }
        Department department = new Department();
        department.setCode(code);
        department.setName(name);
        department.setDescription(body.getOrDefault("description", ""));
        department.setStatus(body.getOrDefault("status", "ACTIVE"));
        Department saved = departmentRepository.save(department);
        auditService.log("DEPARTMENT_CREATED", "Department", saved.getCode(),
                Map.of("name", saved.getName()));
        return toDepartmentView(saved);
    }

    @Transactional
    public Map<String, Object> updateDepartment(Long id, Map<String, String> body) {
        Department department = departmentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Department not found"));
        String oldName = department.getName();
        if (body.containsKey("code")) {
            String code = body.get("code");
            departmentRepository.findByCode(code)
                    .filter(d -> !d.getId().equals(id))
                    .ifPresent(d -> {
                        throw new IllegalArgumentException("Department code already exists: " + code);
                    });
            department.setCode(code);
        }
        if (body.containsKey("name")) {
            String name = body.get("name");
            departmentRepository.findByName(name)
                    .filter(d -> !d.getId().equals(id))
                    .ifPresent(d -> {
                        throw new IllegalArgumentException("Department name already exists: " + name);
                    });
            department.setName(name);
        }
        if (body.containsKey("description")) {
            department.setDescription(body.get("description"));
        }
        if (body.containsKey("status")) {
            department.setStatus(body.get("status"));
        }
        Department saved = departmentRepository.save(department);
        if (body.containsKey("name") && !oldName.equals(saved.getName())) {
            employeeRepository.findAll().stream()
                    .filter(e -> oldName.equals(e.getDepartment()))
                    .forEach(e -> {
                        e.setDepartment(saved.getName());
                        employeeRepository.save(e);
                    });
        }
        auditService.log("DEPARTMENT_UPDATED", "Department", saved.getCode(),
                Map.of("name", saved.getName()));
        return toDepartmentView(saved);
    }

    private Map<String, Object> toEmployeeView(Employee employee) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", employee.getId());
        view.put("employeeNumber", employee.getEmployeeNumber());
        view.put("fullName", employee.getFullName());
        view.put("department", employee.getDepartment());
        view.put("roleId", employee.getRoleId());
        view.put("status", employee.getStatus().name());
        return view;
    }

    private Map<String, Object> toDepartmentView(Department department) {
        long employeeCount = employeeRepository.findAll().stream()
                .filter(e -> department.getName().equals(e.getDepartment()))
                .count();
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", department.getId());
        view.put("code", department.getCode());
        view.put("name", department.getName());
        view.put("description", department.getDescription());
        view.put("status", department.getStatus());
        view.put("employeeCount", employeeCount);
        return view;
    }

    private static String required(Map<String, String> body, String field) {
        String value = body.get(field);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing required field: " + field);
        }
        return value.trim();
    }

    private static EmployeeStatus parseStatus(String status) {
        return EmployeeStatus.valueOf(status.trim().toUpperCase());
    }
}
