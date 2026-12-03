package com.banca.cliente;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.Architectures.layeredArchitecture;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.library.GeneralCodingRules;
import jakarta.persistence.EntityManager;
import java.sql.Statement;

/** Reglas de arquitectura hexagonal y de codificacion verificadas en cada build. */
@AnalyzeClasses(packages = "com.banca.cliente", importOptions = ImportOption.DoNotIncludeTests.class)
class ArquitecturaTest {

    private static final String DOMINIO = "com.banca.cliente.domain..";
    private static final String APLICACION = "com.banca.cliente.application..";

    @ArchTest
    static final ArchRule capasHexagonales = layeredArchitecture()
            .consideringOnlyDependenciesInLayers()
            .layer("Dominio")
            .definedBy(DOMINIO)
            .layer("Aplicacion")
            .definedBy(APLICACION)
            .layer("Infraestructura")
            .definedBy("com.banca.cliente.infrastructure..")
            .layer("Arranque")
            .definedBy("com.banca.cliente", "com.banca.cliente.config..")
            .whereLayer("Arranque")
            .mayNotBeAccessedByAnyLayer()
            .whereLayer("Infraestructura")
            .mayOnlyBeAccessedByLayers("Arranque")
            .whereLayer("Aplicacion")
            .mayOnlyBeAccessedByLayers("Infraestructura", "Arranque");

    @ArchTest
    static final ArchRule dominioEnJavaPuro = noClasses()
            .that()
            .resideInAPackage(DOMINIO)
            .should()
            .dependOnClassesThat()
            .resideOutsideOfPackages("java..", DOMINIO)
            .because("el dominio no depende de frameworks ni de infraestructura");

    @ArchTest
    static final ArchRule aplicacionSinFrameworks = noClasses()
            .that()
            .resideInAPackage(APLICACION)
            .should()
            .dependOnClassesThat()
            .resideOutsideOfPackages("java..", DOMINIO, APLICACION)
            .because("los casos de uso solo conocen el dominio y sus puertos");

    @ArchTest
    static final ArchRule adaptadoresDeSalidaNoConocenLaEntrada = noClasses()
            .that()
            .resideInAPackage("..adapter.out..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..adapter.in..");

    @ArchTest
    static final ArchRule controladoresSoloUsanPuertos = noClasses()
            .that()
            .resideInAPackage("..adapter.in..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..adapter.out.persistence..", "..adapter.out.messaging..", "..application.service..")
            .because("la entrada invoca casos de uso a traves de sus puertos");

    @ArchTest
    static final ArchRule sinConsultasDinamicas = noClasses()
            .should()
            .dependOnClassesThat()
            .belongToAnyOf(EntityManager.class, Statement.class)
            .because("las consultas se declaran de forma estatica y parametrizada (anti-inyeccion SQL/JPQL)");

    @ArchTest
    static final ArchRule sinCiclos =
            slices().matching("com.banca.cliente.(*)..").should().beFreeOfCycles();

    @ArchTest
    static final ArchRule sinInyeccionPorCampo = GeneralCodingRules.NO_CLASSES_SHOULD_USE_FIELD_INJECTION;

    @ArchTest
    static final ArchRule sinSalidaEstandar = GeneralCodingRules.NO_CLASSES_SHOULD_ACCESS_STANDARD_STREAMS;

    @ArchTest
    static final ArchRule sinExcepcionesGenericas = GeneralCodingRules.NO_CLASSES_SHOULD_THROW_GENERIC_EXCEPTIONS;

    @ArchTest
    static final ArchRule sinJavaUtilLogging = GeneralCodingRules.NO_CLASSES_SHOULD_USE_JAVA_UTIL_LOGGING;
}
