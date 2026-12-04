package mx.com.liverpool.customerorders;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import java.util.List;

/**
 * Reglas del monolito modular hexagonal (ADR-0002), verificadas en cada build.
 *
 * <p>Las reglas sobre {@code domain}, {@code application} y los adaptadores web aceptan
 * paquetes vacíos, porque los módulos se llenan fase por fase; en cuanto aparece una clase que
 * podría romperlas, se aplican.
 */
@AnalyzeClasses(
    packages = ArchitectureTest.BASE_PACKAGE,
    importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

  static final String BASE_PACKAGE = "mx.com.liverpool.customerorders";

  private static final List<String> MODULES = List.of("customer", "order", "search");

  @ArchTest
  static final ArchRule coreIsPlainJava =
      noClasses()
          .that()
          .resideInAnyPackage("..domain..", "..application..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              "org.springframework..",
              "com.mongodb..",
              "org.bson..",
              "jakarta.servlet..",
              "com.fasterxml.jackson..",
              BASE_PACKAGE + ".(*).adapter..",
              BASE_PACKAGE + ".(*).config..")
          .because("el núcleo de cada módulo no depende de Spring, de adapter ni de config")
          .allowEmptyShould(true);

  @ArchTest
  static final ArchRule sharedDoesNotKnowTheModules =
      noClasses()
          .that()
          .resideInAPackage(BASE_PACKAGE + ".shared..")
          .should()
          .dependOnClassesThat()
          .resideInAnyPackage(
              BASE_PACKAGE + ".customer..", BASE_PACKAGE + ".order..", BASE_PACKAGE + ".search..")
          .because("shared es la base común y no conoce a los módulos");

  @ArchTest
  static final ArchRule adaptersDoNotUseEachOther =
      slices()
          .matching(BASE_PACKAGE + ".(*).adapter.(*).(*)..")
          .should()
          .notDependOnEachOther()
          .ignoreDependency(
              resideInAPackage("..adapter.in.web.."),
              resideInAPackage(BASE_PACKAGE + ".shared.adapter.in.web.."))
          .because(
              "cada adaptador traduce entre el núcleo y una sola tecnología; los adaptadores web"
                  + " comparten la base web de shared, como Problem Details");

  @ArchTest
  static final ArchRule webAdaptersOnlyCallInputPorts =
      noClasses()
          .that()
          .resideInAPackage("..adapter.in.web..")
          .should()
          .dependOnClassesThat(
              resideInAPackage("..application..")
                  .and(not(resideInAPackage("..application.port.in.."))))
          .because("los adaptadores web solo llaman puertos de entrada")
          .allowEmptyShould(true);

  @ArchTest
  static final ArchRule onlyWebAdaptersUseTheContract =
      noClasses()
          .that()
          .resideOutsideOfPackages(BASE_PACKAGE + ".contract..", "..adapter.in.web..")
          .should()
          .dependOnClassesThat()
          .resideInAPackage(BASE_PACKAGE + ".contract..")
          .because("las interfaces y los DTOs generados de openapi.yaml son del adaptador web");

  @ArchTest
  static final ArchRule modulesAreFreeOfCycles =
      slices()
          .matching(BASE_PACKAGE + ".(*)..")
          .should()
          .beFreeOfCycles()
          .because("los módulos se comunican en una sola dirección");

  @ArchTest
  static void modulesOnlyUseInputPortsAndEventsOfOtherModules(JavaClasses classes) {
    for (String module : MODULES) {
      String modulePackage = BASE_PACKAGE + "." + module;
      noClasses()
          .that()
          .resideOutsideOfPackage(modulePackage + "..")
          .should()
          .dependOnClassesThat(
              resideInAPackage(modulePackage + "..")
                  .and(
                      not(
                          resideInAnyPackage(
                              modulePackage + ".application.port.in..",
                              modulePackage + ".application.event.."))))
          .because("un módulo solo usa de otro sus puertos de entrada y sus eventos")
          .check(classes);
    }
  }
}
