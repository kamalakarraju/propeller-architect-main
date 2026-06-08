package com.corplearning.common;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

class PackageStructureTest {

    @Test
    void commonPackageContainsDomainServices() {
        JavaClasses imported = new ClassFileImporter().importPackages("com.corplearning.common");
        ArchRule rule = classes()
                .that().resideInAPackage("com.corplearning.common..")
                .should().haveSimpleNameNotContaining("Dummy");
        rule.check(imported);
        org.junit.jupiter.api.Assertions.assertTrue(imported.size() >= 30);
    }
}
