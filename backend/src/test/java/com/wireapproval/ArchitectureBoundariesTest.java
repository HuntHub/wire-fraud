package com.wireapproval;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.library.dependencies.SlicesRuleDefinition;
import com.wireapproval.platform.identity.RequestIdentityResolver;
import com.wireapproval.platform.persistence.DynamoWireApprovalRepository;
import com.wireapproval.platform.persistence.InMemoryWireApprovalRepository;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

class ArchitectureBoundariesTest {
    private static final JavaClasses PRODUCTION_CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages("com.wireapproval");

    @Test
    void allProductionClassesResideInThreeTiers() {
        classes()
                .should().resideInAnyPackage(
                        "com.wireapproval.shared..",
                        "com.wireapproval.platform..",
                        "com.wireapproval.features..")
                .check(PRODUCTION_CLASSES);
    }

    @Test
    void sharedRemainsPureJdkWithZeroPlatformOrFeatureImports() {
        classes()
                .that().resideInAPackage("com.wireapproval.shared..")
                .should().onlyDependOnClassesThat()
                .resideInAnyPackage("com.wireapproval.shared..", "java..")
                .check(PRODUCTION_CLASSES);
    }

    @Test
    void platformNeverImportsFeatures() {
        noClasses()
                .that().resideInAPackage("com.wireapproval.platform..")
                .should().dependOnClassesThat()
                .resideInAPackage("com.wireapproval.features..")
                .check(PRODUCTION_CLASSES);
    }

    @Test
    void zeroCrossFeatureImports() {
        SlicesRuleDefinition.slices()
                .matching("com.wireapproval.features.(*)..")
                .should().notDependOnEachOther()
                .check(PRODUCTION_CLASSES);
    }

    @Test
    void allFeatureClassesResideInsideVersionedSlice() {
        classes()
                .that().resideInAPackage("com.wireapproval.features..")
                .should().resideInAPackage("com.wireapproval.features.*.v*..")
                .check(PRODUCTION_CLASSES);
    }

    @Test
    void zeroCrossVersionImportsWithinFeature() {
        SlicesRuleDefinition.slices()
                .matching("com.wireapproval.features.(*).(v*)..")
                .should().notDependOnEachOther()
                .allowEmptyShould(true)
                .check(PRODUCTION_CLASSES);
    }

    @Test
    void featureControllersAndServicesDependOnlyOnRepositoryAndGatewayPorts() {
        noClasses()
                .that().resideInAPackage("com.wireapproval.features..")
                .and().resideOutsideOfPackage("..worker..")
                .and().haveSimpleNameNotEndingWith("Config")
                .should().dependOnClassesThat()
                .resideInAnyPackage("software.amazon.awssdk..", "com.amazonaws..")
                .orShould().dependOnClassesThat()
                .areAssignableTo(DynamoWireApprovalRepository.class)
                .orShould().dependOnClassesThat()
                .areAssignableTo(InMemoryWireApprovalRepository.class)
                .check(PRODUCTION_CLASSES);
    }

    @Test
    void callerHeadersOnlyReadInRequestIdentityResolver() {
        noClasses()
                .that().areNotAssignableTo(RequestIdentityResolver.class)
                .should().callMethod(HttpServletRequest.class, "getHeader", String.class)
                .check(PRODUCTION_CLASSES);
    }

    @Test
    void responseRecordsNeverExposeTaskTokenField() {
        fields()
                .that().areDeclaredInClassesThat().haveSimpleNameEndingWith("Response")
                .should().notHaveName("taskToken")
                .check(PRODUCTION_CLASSES);
    }

    @Test
    void responseRecordsNeverExposeTaskTokenAccessor() {
        methods()
                .that().areDeclaredInClassesThat().haveSimpleNameEndingWith("Response")
                .should().notHaveName("taskToken")
                .check(PRODUCTION_CLASSES);
    }

    @Test
    void featurePackagesNeverDependOnAwsSdkExceptWorkersAndSliceConfig() {
        noClasses()
                .that().resideInAPackage("com.wireapproval.features..")
                .and().resideOutsideOfPackage("..worker..")
                .and().haveSimpleNameNotEndingWith("Config")
                .should().dependOnClassesThat()
                .resideInAnyPackage("software.amazon.awssdk..", "com.amazonaws..")
                .check(PRODUCTION_CLASSES);
    }
}
