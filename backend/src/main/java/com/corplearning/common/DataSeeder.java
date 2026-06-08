package com.corplearning.common;

import com.corplearning.common.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

@Configuration
public class DataSeeder {

    @Bean
    CommandLineRunner seed(EmployeeRepository employees,
                           DepartmentRepository departments,
                           CompetencyRepository competencies,
                           RoleCompetencyRequirementRepository requirements,
                           TrainingAttendanceRepository attendance,
                           AssessmentScoreRepository assessments,
                           CompetencyMilestoneRepository milestones,
                           IngestionErrorRepository ingestionErrors,
                           RiskRuleService ruleService,
                           ProfileService profileService,
                           RiskEvaluationService riskEvaluation,
                           InterventionService interventionService) {
        return args -> {
            if (employees.count() > 0) return;

            dept(departments, "OPS", "Operations", "Warehouse and field operations");
            dept(departments, "IT", "IT", "Information technology");
            dept(departments, "HR", "Human Resources", "People operations and L&D coordination");

            Competency fork = comp(competencies, "FORKLIFT", "Forklift Safety");
            Competency cyber = comp(competencies, "CYBER", "Cybersecurity Awareness");
            req(requirements, "WAREHOUSE_OPERATOR", fork.getId(), 3, LocalDate.now().minusDays(5));
            req(requirements, "OFFICE_STAFF", cyber.getId(), 2, LocalDate.now().plusDays(60));
            req(requirements, "HR_COORDINATOR", cyber.getId(), 2, LocalDate.now().plusDays(90));

            Employee e1 = emp(employees, "EMP-ACTIVE-01", "Alex Morgan", "Operations", "WAREHOUSE_OPERATOR");
            Employee e2 = emp(employees, "EMP-RISK-ATT-01", "Jamie Brooks", "Operations", "WAREHOUSE_OPERATOR");
            Employee e3 = emp(employees, "EMP-RISK-SCR-01", "Sam Rivera", "IT", "OFFICE_STAFF");
            Employee e4 = emp(employees, "EMP-RISK-MS-01", "Taylor Chen", "Operations", "WAREHOUSE_OPERATOR");
            Employee e5 = emp(employees, "EMP-BOUNDARY-01", "Jordan Lee", "Operations", "WAREHOUSE_OPERATOR");
            Employee e6 = emp(employees, "EMP-CRIT-ATT-01", "Marcus Hale", "Operations", "WAREHOUSE_OPERATOR");
            Employee e7 = emp(employees, "EMP-SCORE-DROP-01", "Priya Nair", "IT", "OFFICE_STAFF");
            Employee e8 = emp(employees, "EMP-COMPOSITE-01", "Diego Santos", "Operations", "WAREHOUSE_OPERATOR");
            Employee e9 = emp(employees, "EMP-CYBER-GAP-01", "Nina Patel", "IT", "OFFICE_STAFF");
            Employee e10 = emp(employees, "EMP-STAR-01", "Chris Okonkwo", "Human Resources", "HR_COORDINATOR");
            Employee eMgr = emp(employees, "EMP-MGR-01", "Morgan Supervisor", "Operations", "LINE_MANAGER");
            Employee eInactive = empTerminated(employees, "EMP-INACTIVE-01", "Pat Former", "Operations", "WAREHOUSE_OPERATOR");

            e1.setManagerId(eMgr.getId());
            e2.setManagerId(eMgr.getId());
            e4.setManagerId(eMgr.getId());
            employees.save(e1);
            employees.save(e2);
            employees.save(e4);

            seedAttendance(attendance, eInactive, 6, 10);
            assess(assessments, eInactive, "A-INACT-1", 70, 100, LocalDate.now().minusDays(120));
            seedAttendance(attendance, e1, 9, 10);
            seedAttendance(attendance, e2, 7, 10);
            seedAttendancePct(attendance, e5, 75, 100);
            seedAttendance(attendance, e4, 8, 10);
            seedAttendance(attendance, e6, 5, 10);
            seedAttendance(attendance, e8, 7, 10);
            seedAttendance(attendance, e9, 10, 10);
            seedAttendance(attendance, e10, 10, 10);
            seedAttendanceTrend(attendance, e7, 4, 15, 14, 15);

            assess(assessments, e1, "A1", 88, 100);
            assess(assessments, e3, "A0", 88, 100, LocalDate.now().minusDays(75));
            assess(assessments, e3, "A2", 55, 100, LocalDate.now().minusDays(14));
            assess(assessments, e3, "A3", 58, 100, LocalDate.now().minusDays(7));
            assess(assessments, e5, "A4", 85, 100);
            assess(assessments, e6, "A-MH-1", 78, 100);
            assess(assessments, e7, "A-PN-OLD", 92, 100, LocalDate.now().minusDays(80));
            assess(assessments, e7, "A-PN-MID", 86, 100, LocalDate.now().minusDays(45));
            assess(assessments, e7, "A-PN-NEW", 52, 100, LocalDate.now().minusDays(5));
            assess(assessments, e8, "A-DS-1", 62, 100);
            assess(assessments, e9, "A-NP-1", 55, 100);
            assess(assessments, e10, "A-CO-1", 96, 100);

            mile(milestones, e1, fork.getId(), 2);
            mile(milestones, e4, fork.getId(), 2);
            mile(milestones, e5, fork.getId(), 2);
            mile(milestones, e6, fork.getId(), 2);
            mile(milestones, e8, fork.getId(), 2);
            mile(milestones, e10, cyber.getId(), 2);

            for (CorporateRiskRules.RuleDef def : CorporateRiskRules.all()) {
                ruleService.saveDraft(def.ruleId, def.name, def.severity, def.definitionJson);
            }
            ruleService.listAll().forEach(r -> ruleService.activate(r.getId()));

            List<Employee> allEmployees = Arrays.asList(e1, e2, e3, e4, e5, e6, e7, e8, e9, e10);
            allEmployees.forEach(e -> profileService.refreshProfile(e.getId()));
            riskEvaluation.evaluateAll();

            seedIngestionError(ingestionErrors, "attendance", "Unknown employee: EMP-UNKNOWN-99",
                    "[{\"employeeNumber\":\"EMP-UNKNOWN-99\",\"sessionId\":\"S-REPLAY-1\",\"courseId\":\"MAND-101\",\"sessionDate\":\"2026-06-03\",\"status\":\"PRESENT\",\"mandatory\":true}]");
            seedIngestionError(ingestionErrors, "assessment", "Missing required field: employeeNumber",
                    "[{\"assessmentId\":\"ASSESS-BAD\",\"assessedAt\":\"2026-06-03\",\"score\":50,\"maxScore\":100}]");

            seedInterventions(interventionService, e2, e3, e4, e5, e6, e8);
        };
    }

    private static void seedInterventions(InterventionService service, Employee e2, Employee e3,
                                          Employee e4, Employee e5, Employee e6, Employee e8) {
        service.assign(e2.getId(), "REMEDIAL_TRAINING", "Sarah Jenkins",
                LocalDate.now().plusDays(3), null, "Mandatory attendance refresher for low attendance risk", false);
        service.assign(e3.getId(), "COACHING", "Mike Thompson",
                LocalDate.now().plusDays(1), null, "Weekly coaching for consecutive low assessment scores", false);
        InterventionEntity e4Intervention = service.assign(e4.getId(), "REMEDIAL_TRAINING", "Sarah Jenkins",
                LocalDate.now().plusDays(5), null, "Competency milestone catch-up session", false);
        service.updateStatus(e4Intervention.getId(), "IN_PROGRESS", "Session scheduled with trainer");
        InterventionEntity completed = service.assign(e5.getId(), "MENTORING", "Alex Morgan",
                LocalDate.now().minusDays(14), null, "Boundary-case attendance mentoring", false);
        service.recordOutcome(completed.getId(), "ATTENDANCE_IMPROVED",
                "Employee attended all sessions; attendance back above threshold");
        service.assign(e6.getId(), "REMEDIAL_TRAINING", "Sarah Jenkins",
                LocalDate.now().plusDays(2), null, "Critical mandatory attendance — immediate remediation", false);
        service.assign(e8.getId(), "COACHING", "Mike Thompson",
                LocalDate.now().plusDays(4), null, "Composite attendance and assessment support plan", false);
    }

    private static void seedIngestionError(IngestionErrorRepository repo, String source, String message, String payload) {
        IngestionError err = new IngestionError();
        err.setSourceType(source);
        err.setErrorMessage(message);
        err.setPayloadJson(payload);
        err.setCorrelationId("SEED-" + source);
        err.setResolved(false);
        err.setCreatedAt(Instant.now());
        repo.save(err);
    }

    private static Department dept(DepartmentRepository repo, String code, String name, String description) {
        Department d = new Department();
        d.setCode(code);
        d.setName(name);
        d.setDescription(description);
        d.setStatus("ACTIVE");
        return repo.save(d);
    }

    private static Competency comp(CompetencyRepository repo, String code, String name) {
        Competency c = new Competency();
        c.setCode(code);
        c.setName(name);
        return repo.save(c);
    }

    private static void req(RoleCompetencyRequirementRepository repo, String role, Long compId, int level, LocalDate target) {
        RoleCompetencyRequirement r = new RoleCompetencyRequirement();
        r.setRoleId(role);
        r.setCompetencyId(compId);
        r.setRequiredLevel(level);
        r.setTargetDate(target);
        repo.save(r);
    }

    private static Employee empTerminated(EmployeeRepository repo, String num, String name, String dept, String role) {
        Employee e = emp(repo, num, name, dept, role);
        e.setStatus(EmployeeStatus.TERMINATED);
        return repo.save(e);
    }

    private static Employee emp(EmployeeRepository repo, String num, String name, String dept, String role) {
        Employee e = new Employee();
        e.setEmployeeNumber(num);
        e.setFullName(name);
        e.setDepartment(dept);
        e.setRoleId(role);
        e.setStatus(EmployeeStatus.ACTIVE);
        e.setContactEmail(num.toLowerCase().replace("-", ".") + "@corp.example.com");
        e.setContactPhone("555-010" + String.format("%02d", Math.abs(num.hashCode() % 100)));
        return repo.save(e);
    }

    private static void seedAttendance(TrainingAttendanceRepository repo, Employee e, int present, int total) {
        for (int i = 0; i < total; i++) {
            TrainingAttendance a = new TrainingAttendance();
            a.setEmployeeId(e.getId());
            a.setSessionId("S-" + e.getEmployeeNumber() + "-" + i);
            a.setCourseId("MAND-101");
            a.setSessionDate(LocalDate.now().minusDays(i));
            a.setStatus(i < present ? "PRESENT" : "ABSENT");
            a.setMandatory(true);
            repo.save(a);
        }
    }

    private static void seedAttendancePct(TrainingAttendanceRepository repo, Employee e, int presentPct, int totalPct) {
        int total = 4;
        int present = (int) Math.round(total * presentPct / 100.0);
        seedAttendance(repo, e, present, total);
    }

    /** Recent window (days 0..recentDays-1) vs prior window for attendance trend decline demos. */
    private static void seedAttendanceTrend(TrainingAttendanceRepository repo, Employee e,
                                            int presentRecent, int recentDays,
                                            int presentPrior, int priorDays) {
        int day = 0;
        for (int i = 0; i < recentDays; i++, day++) {
            saveSession(repo, e, day, i < presentRecent);
        }
        for (int i = 0; i < priorDays; i++, day++) {
            saveSession(repo, e, day, i < presentPrior);
        }
    }

    private static void saveSession(TrainingAttendanceRepository repo, Employee e, int daysAgo, boolean present) {
        TrainingAttendance a = new TrainingAttendance();
        a.setEmployeeId(e.getId());
        a.setSessionId("S-" + e.getEmployeeNumber() + "-D" + daysAgo);
        a.setCourseId("MAND-101");
        a.setSessionDate(LocalDate.now().minusDays(daysAgo));
        a.setStatus(present ? "PRESENT" : "ABSENT");
        a.setMandatory(true);
        repo.save(a);
    }

    private static void assess(AssessmentScoreRepository repo, Employee e, String id, double score, double max) {
        assess(repo, e, id, score, max, LocalDate.now());
    }

    private static void assess(AssessmentScoreRepository repo, Employee e, String id, double score, double max, LocalDate date) {
        AssessmentScore a = new AssessmentScore();
        a.setEmployeeId(e.getId());
        a.setAssessmentId(id);
        a.setScore(BigDecimal.valueOf(score));
        a.setMaxScore(BigDecimal.valueOf(max));
        a.setAssessedAt(date);
        repo.save(a);
    }

    private static void mile(CompetencyMilestoneRepository repo, Employee e, Long compId, int level) {
        CompetencyMilestone m = new CompetencyMilestone();
        m.setEmployeeId(e.getId());
        m.setCompetencyId(compId);
        m.setAchievedLevel(level);
        m.setEffectiveDate(LocalDate.now().minusDays(10));
        m.setStatus("ACHIEVED");
        repo.save(m);
    }
}
