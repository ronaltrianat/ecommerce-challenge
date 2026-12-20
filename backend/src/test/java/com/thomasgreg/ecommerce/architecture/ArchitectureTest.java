package com.thomasgreg.ecommerce.architecture;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.equivalentTo;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noFields;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import java.time.Clock;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RestController;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.library.GeneralCodingRules;

import jakarta.persistence.Entity;

/**
 * The architecture is enforced by the build, not by good intentions: breaking a boundary fails the tests.
 * <ul>
 * <li>Modules are independent: they only talk through each other's {@code api} package.</li>
 * <li>Inside a module: web &rarr; application &rarr; domain, never the other way.</li>
 * <li>The pricing rules are pure Java: no Spring, no persistence, no wall clock.</li>
 * </ul>
 */
class ArchitectureTest {

	private static final String ROOT = "com.thomasgreg.ecommerce";
	private static final List<String> MODULES = List.of("users", "catalog", "inventory", "promotions", "orders", "reporting", "audit");

	private static final JavaClasses CLASSES = new ClassFileImporter()
		.withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
		.importPackages(ROOT);

	@Test
	void modulesHaveNoCyclicDependencies() {
		slices().matching(ROOT + ".(*)..").should().beFreeOfCycles().check(CLASSES);
	}

	/** One test per module: its classes may use other modules only through their {@code api} package. */
	@TestFactory
	Stream<DynamicTest> modulesOnlyUseEachOthersPublicApi() {
		return MODULES.stream().map(module -> DynamicTest.dynamicTest(module + " uses other modules only through api", () -> {
			String[] otherInternals = MODULES.stream().filter(m -> !m.equals(module))
				.flatMap(m -> Stream.of(ROOT + "." + m + ".application..", ROOT + "." + m + ".domain..", ROOT + "." + m + ".web.."))
				.toArray(String[]::new);
			noClasses().that().resideInAPackage(ROOT + "." + module + "..")
				.should().dependOnClassesThat(resideInAnyPackage(otherInternals))
				.because("modules must only use the 'api' package of other modules")
				.check(CLASSES);
		}));
	}

	@Test
	void reportingIsAnIndependentReadSide() {
		noClasses().that().resideInAPackage(ROOT + ".reporting..")
			.should().dependOnClassesThat().resideInAnyPackage(MODULES.stream().filter(m -> !m.equals("reporting"))
				.map(m -> ROOT + "." + m + "..").toArray(String[]::new))
			.check(CLASSES);
	}

	@Test
	void sharedAndConfigDoNotDependOnAnyModule() {
		noClasses().that().resideInAnyPackage(ROOT + ".shared..", ROOT + ".config..")
			.should().dependOnClassesThat().resideInAnyPackage(MODULES.stream().map(m -> ROOT + "." + m + "..").toArray(String[]::new))
			.check(CLASSES);
	}

	@Test
	void nothingDependsOnConfig() {
		noClasses().that().resideOutsideOfPackage(ROOT + ".config..")
			.should().dependOnClassesThat().resideInAPackage(ROOT + ".config..")
			.check(CLASSES);
	}

	@Test
	void domainDoesNotKnowApplicationOrWeb() {
		noClasses().that().resideInAPackage("..domain..")
			.should().dependOnClassesThat().resideInAnyPackage("..application..", "..web..")
			.check(CLASSES);
	}

	@Test
	void applicationDoesNotKnowWeb() {
		noClasses().that().resideInAPackage("..application..")
			.should().dependOnClassesThat().resideInAPackage("..web..")
			.check(CLASSES);
	}

	@Test
	void apiPackagesStayFreeOfImplementationDetails() {
		noClasses().that().resideInAPackage("..api..")
			.should().dependOnClassesThat().resideInAnyPackage("..application..", "..domain..", "..web..", "jakarta.persistence..")
			.check(CLASSES);
	}

	@Test
	void pricingRulesArePureJava() {
		noClasses().that().resideInAPackage("..promotions.domain.pricing..")
			.should().dependOnClassesThat().resideInAnyPackage("org.springframework..", "jakarta..", "java.sql..")
			.because("pricing must be testable with plain values, without a framework or a database")
			.check(CLASSES);
		noClasses().that().resideInAPackage("..promotions.domain.pricing..")
			.should().dependOnClassesThat(equivalentTo(Clock.class))
			.because("pricing receives 'now' as a value; reading the wall clock would make it untestable")
			.check(CLASSES);
	}

	@Test
	void entitiesLiveInDomainControllersInWebAndTransactionsInApplication() {
		classes().that().areAnnotatedWith(Entity.class).should().resideInAPackage("..domain..").check(CLASSES);
		classes().that().areAnnotatedWith(RestController.class).should().resideInAPackage("..web..").check(CLASSES);
		methods().that().areAnnotatedWith(Transactional.class).should().beDeclaredInClassesThat().resideInAPackage("..application..")
			.check(CLASSES);
	}

	@Test
	void noFieldInjectionAndNoConsoleOrJulLogging() {
		noFields().should().beAnnotatedWith(Autowired.class).check(CLASSES);
		GeneralCodingRules.NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS.check(CLASSES);
		GeneralCodingRules.NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING.check(CLASSES);
	}

}
