package com.corplearning.common;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
class RuleSchemaValidatorTest {

    @Autowired RiskRuleSchemaValidator validator;

    @Test
    void seededRuleDefinitionPassesValidation() {
        String json = "{\"ruleId\":\"R-TEST\",\"severity\":\"MEDIUM\",\"conditions\":{\"operator\":\"AND\",\"criteria\":[{\"metric\":\"attendance_percentage\",\"operator\":\"less_than\",\"value\":80}]}}";
        assertDoesNotThrow(() -> validator.validate(json));
    }

    @Test
    void invalidSeverityRejected() {
        String json = "{\"severity\":\"INVALID\",\"conditions\":{\"operator\":\"AND\",\"criteria\":[]}}";
        assertThrows(IllegalArgumentException.class, () -> validator.validate(json));
    }

    @Test
    void missingConditionsRejected() {
        assertThrows(IllegalArgumentException.class, () -> validator.validate("{\"severity\":\"LOW\"}"));
    }
}
