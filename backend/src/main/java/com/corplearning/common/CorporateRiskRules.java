package com.corplearning.common;

import java.util.Arrays;
import java.util.List;

/** Fifteen corporate learning risk rules (implementation guide aligned). */
final class CorporateRiskRules {

    private CorporateRiskRules() {}

    static final class RuleDef {
        final String ruleId;
        final String name;
        final String severity;
        final String definitionJson;

        RuleDef(String ruleId, String name, String severity, String definitionJson) {
            this.ruleId = ruleId;
            this.name = name;
            this.severity = severity;
            this.definitionJson = definitionJson;
        }
    }

    static List<RuleDef> all() {
        return Arrays.asList(
                def("R-ATT-01", "Low Mandatory Attendance", "HIGH",
                        "{\"ruleId\":\"R-ATT-01\",\"severity\":\"HIGH\",\"actions\":{\"alert\":[\"ld_admin\",\"trainer\"],\"intervention\":[\"attendance_intervention\",\"remedial_training\"]},\"conditions\":{\"operator\":\"AND\",\"criteria\":[{\"metric\":\"attendance_percentage\",\"scope\":\"mandatory_courses\",\"period\":\"30_days\",\"operator\":\"less_than\",\"value\":75}]}}"),
                def("R-ATT-02", "Moderate Attendance Warning", "LOW",
                        "{\"ruleId\":\"R-ATT-02\",\"severity\":\"LOW\",\"actions\":{\"alert\":[\"trainer\"],\"intervention\":[\"attendance_monitoring\"]},\"conditions\":{\"operator\":\"AND\",\"criteria\":[{\"metric\":\"attendance_percentage\",\"scope\":\"mandatory_courses\",\"operator\":\"less_than\",\"value\":90}]}}"),
                def("R-ATT-03", "Critical Attendance Below 70%", "CRITICAL",
                        "{\"ruleId\":\"R-ATT-03\",\"severity\":\"CRITICAL\",\"actions\":{\"alert\":[\"ld_admin\",\"compliance\"],\"intervention\":[\"attendance_intervention\",\"remedial_training\"]},\"conditions\":{\"operator\":\"AND\",\"criteria\":[{\"metric\":\"attendance_percentage\",\"scope\":\"mandatory_courses\",\"operator\":\"less_than\",\"value\":70}]}}"),
                def("R-ATT-04", "Declining Attendance Trend", "HIGH",
                        "{\"ruleId\":\"R-ATT-04\",\"severity\":\"HIGH\",\"actions\":{\"alert\":[\"trainer\"],\"intervention\":[\"attendance_monitoring\",\"coaching\"]},\"conditions\":{\"operator\":\"AND\",\"criteria\":[{\"metric\":\"attendance_trend_decline\",\"period\":\"60_days\",\"operator\":\"greater_than\",\"value\":10}]}}"),
                def("R-SCR-01", "Consecutive Low Scores", "HIGH",
                        "{\"ruleId\":\"R-SCR-01\",\"severity\":\"HIGH\",\"actions\":{\"alert\":[\"trainer\"],\"intervention\":[\"remedial_training\",\"coaching\"]},\"conditions\":{\"operator\":\"AND\",\"criteria\":[{\"metric\":\"consecutive_low_assessments\",\"operator\":\"greater_than\",\"value\":1}]}}"),
                def("R-SCR-02", "Failing Latest Assessment", "HIGH",
                        "{\"ruleId\":\"R-SCR-02\",\"severity\":\"HIGH\",\"actions\":{\"alert\":[\"trainer\",\"ld_admin\"],\"intervention\":[\"remedial_training\",\"assessment_review\"]},\"conditions\":{\"operator\":\"AND\",\"criteria\":[{\"metric\":\"latest_assessment_percentage\",\"operator\":\"less_than\",\"value\":60}]}}"),
                def("R-SCR-03", "Score Decline Over 60 Days", "HIGH",
                        "{\"ruleId\":\"R-SCR-03\",\"severity\":\"HIGH\",\"actions\":{\"alert\":[\"trainer\"],\"intervention\":[\"assessment_review\",\"study_skills_workshop\"]},\"conditions\":{\"operator\":\"AND\",\"criteria\":[{\"metric\":\"score_trend_decline\",\"period\":\"60_days\",\"operator\":\"greater_than\",\"value\":20}]}}"),
                def("R-SCR-04", "Below Role Proficiency Threshold", "MEDIUM",
                        "{\"ruleId\":\"R-SCR-04\",\"severity\":\"MEDIUM\",\"actions\":{\"alert\":[\"trainer\"],\"intervention\":[\"differentiated_instruction\"]},\"conditions\":{\"operator\":\"AND\",\"criteria\":[{\"metric\":\"latest_assessment_percentage\",\"operator\":\"less_than\",\"value\":70}]}}"),
                def("R-MS-01", "Milestone Slip Past Target", "CRITICAL",
                        "{\"ruleId\":\"R-MS-01\",\"severity\":\"CRITICAL\",\"actions\":{\"alert\":[\"ld_admin\",\"compliance\"],\"intervention\":[\"milestone_focused_support\",\"remedial_training\"]},\"conditions\":{\"operator\":\"AND\",\"criteria\":[{\"metric\":\"competency_milestone_gap\",\"operator\":\"equals\",\"value\":1}]}}"),
                def("R-MS-02", "Competency Level Below Required", "HIGH",
                        "{\"ruleId\":\"R-MS-02\",\"severity\":\"HIGH\",\"actions\":{\"alert\":[\"trainer\"],\"intervention\":[\"milestone_focused_support\"]},\"conditions\":{\"operator\":\"AND\",\"criteria\":[{\"metric\":\"competency_level_gap\",\"operator\":\"greater_than\",\"value\":0}]}}"),
                def("R-CMP-01", "Composite Attendance and Score Risk", "MEDIUM",
                        "{\"ruleId\":\"R-CMP-01\",\"severity\":\"MEDIUM\",\"actions\":{\"alert\":[\"ld_admin\"],\"intervention\":[\"comprehensive_support_plan\"]},\"conditions\":{\"operator\":\"AND\",\"criteria\":[{\"metric\":\"attendance_percentage\",\"scope\":\"mandatory_courses\",\"operator\":\"less_than\",\"value\":80},{\"metric\":\"latest_assessment_percentage\",\"operator\":\"less_than\",\"value\":70}]}}"),
                def("R-CMP-02", "Attendance Plus Milestone Gap", "CRITICAL",
                        "{\"ruleId\":\"R-CMP-02\",\"severity\":\"CRITICAL\",\"actions\":{\"alert\":[\"ld_admin\",\"compliance\"],\"intervention\":[\"case_management\",\"remedial_training\"]},\"conditions\":{\"operator\":\"AND\",\"criteria\":[{\"metric\":\"attendance_percentage\",\"scope\":\"mandatory_courses\",\"operator\":\"less_than\",\"value\":85},{\"metric\":\"competency_milestone_gap\",\"operator\":\"equals\",\"value\":1}]}}"),
                def("R-SAF-01", "Safety Training Non-Compliance", "CRITICAL",
                        "{\"ruleId\":\"R-SAF-01\",\"severity\":\"CRITICAL\",\"applicableTo\":{\"roles\":[\"WAREHOUSE_OPERATOR\"],\"departments\":[\"Operations\"]},\"actions\":{\"alert\":[\"compliance\",\"ld_admin\"],\"intervention\":[\"safety_remediation\",\"mandatory_retraining\"]},\"conditions\":{\"operator\":\"AND\",\"criteria\":[{\"metric\":\"attendance_percentage\",\"scope\":\"mandatory_courses\",\"operator\":\"less_than\",\"value\":95}]}}"),
                def("R-CYB-01", "Cybersecurity Assessment Risk", "HIGH",
                        "{\"ruleId\":\"R-CYB-01\",\"severity\":\"HIGH\",\"applicableTo\":{\"roles\":[\"OFFICE_STAFF\",\"HR_COORDINATOR\"],\"departments\":[\"IT\",\"Human Resources\"]},\"actions\":{\"alert\":[\"trainer\"],\"intervention\":[\"cyber_remediation\",\"coaching\"]},\"conditions\":{\"operator\":\"AND\",\"criteria\":[{\"metric\":\"latest_assessment_percentage\",\"operator\":\"less_than\",\"value\":80}]}}"),
                def("R-OR-01", "Multiple Medium Risk Signals", "MEDIUM",
                        "{\"ruleId\":\"R-OR-01\",\"severity\":\"MEDIUM\",\"actions\":{\"alert\":[\"ld_admin\"],\"intervention\":[\"case_management\"]},\"conditions\":{\"operator\":\"OR\",\"criteria\":[{\"metric\":\"attendance_percentage\",\"scope\":\"mandatory_courses\",\"operator\":\"less_than\",\"value\":85},{\"metric\":\"score_trend_decline\",\"period\":\"60_days\",\"operator\":\"greater_than\",\"value\":15}]}}")
        );
    }

    private static RuleDef def(String ruleId, String name, String severity, String json) {
        return new RuleDef(ruleId, name, severity, json);
    }
}
