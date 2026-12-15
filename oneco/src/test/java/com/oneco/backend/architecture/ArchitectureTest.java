package com.oneco.backend.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.repository.Repository;
import org.springframework.stereotype.Service;

import com.oneco.backend.OnecoApplication;
import com.oneco.backend.global.security.jwt.JwtPrincipal;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packagesOf = OnecoApplication.class, importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {
    @ArchTest
    static final ArchRule applicationDoesNotUseInfrastructure = noClasses().that().resideInAPackage("..application..")
        .should().dependOnClassesThat().resideInAPackage("..infrastructure..");

    @ArchTest
    static final ArchRule applicationDoesNotUsePresentation = noClasses().that().resideInAPackage("..application..")
        .should().dependOnClassesThat().resideInAPackage("..presentation..");

    @ArchTest
    static final ArchRule presentationDoesNotUseServices = noClasses().that().resideInAPackage("..presentation..")
        .should().dependOnClassesThat().areAnnotatedWith(Service.class);

    @ArchTest
    static final ArchRule presentationDoesNotUseInfrastructure = noClasses().that().resideInAPackage("..presentation..")
        .should().dependOnClassesThat().resideInAPackage("..infrastructure..");

    @ArchTest
    static final ArchRule domainDoesNotUseInfrastructure = noClasses().that().resideInAPackage("..domain..")
        .should().dependOnClassesThat().resideInAPackage("..infrastructure..");

    @ArchTest
    static final ArchRule springDataRepositoriesAreInfrastructure = classes().that().areAssignableTo(Repository.class)
        .should().resideInAPackage("..infrastructure..");

    @ArchTest
    static final ArchRule topLevelPackagesHaveNoCycles = slices().matching("com.oneco.backend.(*)..")
        .should().beFreeOfCycles();

    @ArchTest
    static final ArchRule domainDoesNotUseApplicationOrPresentation = noClasses().that().resideInAPackage("..domain..")
        .should().dependOnClassesThat().resideInAnyPackage("..application..", "..presentation..");

    @ArchTest
    static final ArchRule portsAreInterfaces = classes().that()
        .resideInAnyPackage("..application.port.in..", "..application.port.out..").should().beInterfaces();

    @ArchTest
    static final ArchRule presentationDoesNotUseOutputPortsOrPersistence = noClasses().that()
        .resideInAPackage("..presentation..").should().dependOnClassesThat()
        .resideInAnyPackage("..application.port.out..", "..infrastructure.persistence..");

    @ArchTest
    static final ArchRule presentationDoesNotUseRepositories = noClasses().that().resideInAPackage("..presentation..")
        .should().dependOnClassesThat().areAssignableTo(Repository.class);

    @ArchTest
    static final ArchRule infrastructureDoesNotUsePresentation = noClasses().that().resideInAPackage("..infrastructure..")
        .should().dependOnClassesThat().resideInAPackage("..presentation..");

    @ArchTest
    static final ArchRule applicationDoesNotUseRepositories = noClasses().that().resideInAPackage("..application..")
        .should().dependOnClassesThat().areAssignableTo(Repository.class);

    @ArchTest
    static final ArchRule applicationDoesNotUseRedisTemplate = noClasses().that().resideInAPackage("..application..")
        .should().dependOnClassesThat().areAssignableTo(RedisTemplate.class);

    @ArchTest
    static final ArchRule studyApplicationDoesNotUseJwtPrincipal = noClasses().that()
        .resideInAPackage("..StudyRecord.application..").should().dependOnClassesThat().areAssignableTo(JwtPrincipal.class);
}
