package com.urlshortener.backend.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@AnalyzeClasses(packages = "com.urlshortener.backend", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    // domain 層不依賴 Spring
    @ArchTest
    static final ArchRule domain_has_no_spring = noClasses()
            .that()
            .resideInAPackage("..domain..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("org.springframework..")
            .because("the domain is the framework-free core of the hexagon: business rules stay "
                    + "unit-testable without a Spring context and unaffected by adapter changes");

    // 確保繼承 OncePerRequestFilter 的 filter 沒有 @Component 這個 annotation，也包含 @Service, @Configuration, @Controller
    @ArchTest
    static final ArchRule security_filters_must_not_be_components = noClasses()
            .that()
            .resideInAPackage("..infrastructure.security..")
            .and()
            .areAssignableTo(OncePerRequestFilter.class)
            .should()
            .beMetaAnnotatedWith(Component.class)
            .because("Spring Boot auto-registers every Filter bean on /*, so it would run a second time "
                    + "outside the security chain; SecurityConfig instantiates these filters with new on purpose");

    @ArchTest
    static final ArchRule application_does_not_depend_on_infrastructure = noClasses()
            .that()
            .resideInAPackage("..application..")
            .should()
            .dependOnClassesThat()
            .resideInAPackage("..infrastructure..")
            .because(
                    "services use adapters only through ports, so an adapter can be replaced or made to degrade (B-08) without touching a service");

    @ArchTest
    static final ArchRule domain_does_not_depend_on_outer_layers = noClasses()
            .that()
            .resideInAPackage("..domain..")
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("..application..", "..infrastructure..", "..interfaces..")
            .because("ports and models in the domain are imported by every other layer");
}
