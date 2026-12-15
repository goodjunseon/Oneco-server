package com.oneco.backend.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.oneco.backend.OnecoApplication;
import com.oneco.backend.StudyRecord.application.port.in.StartQuizAttemptUseCase;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packagesOf = OnecoApplication.class, importOptions = ImportOption.DoNotIncludeTests.class)
class StartQuizAttemptArchitectureTest {

	@ArchTest
	static final ArchRule startQuizAttemptDoesNotDependOnInfrastructure = noClasses()
		.that().implement(StartQuizAttemptUseCase.class)
		.should().dependOnClassesThat().resideInAPackage("..infrastructure..")
		.allowEmptyShould(false);
}
