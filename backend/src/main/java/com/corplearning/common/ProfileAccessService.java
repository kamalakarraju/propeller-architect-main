package com.corplearning.common;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import javax.servlet.http.HttpServletRequest;

@Service
public class ProfileAccessService {

    private final EmployeeRepository employeeRepository;

    @Value("${corp-learning.rbac.enabled:false}")
    private boolean rbacEnabled;

    public ProfileAccessService(EmployeeRepository employeeRepository) {
        this.employeeRepository = employeeRepository;
    }

    public void assertCanViewEmployee(HttpServletRequest request, Long employeeId) {
        if (!rbacEnabled) return;
        UserRole role = RequestContext.role(request);
        if (role != UserRole.EMPLOYEE) return;

        String allowedNumber = RequestContext.employeeNumber(request);
        if (allowedNumber == null || allowedNumber.isBlank()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Employee identity required");
        }
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Employee not found"));
        if (!allowedNumber.equals(employee.getEmployeeNumber())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied to other employee profiles");
        }
    }
}
