package com.urlshortener.backend.architecture;

import static com.tngtech.archunit.core.domain.JavaCall.Predicates.target;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.assignableTo;
import static com.tngtech.archunit.core.domain.properties.HasName.Predicates.nameMatching;
import static com.tngtech.archunit.core.domain.properties.HasOwner.Predicates.With.owner;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import java.net.InetAddress;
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

    // 不准查名稱（正向或反向 DNS）：限流、點擊記錄都在請求路徑上，查名稱會卡住請求執行緒，查多久由 IP 的擁有者決定。
    // 用 assignableTo：呼叫記錄的是宣告型別，Inet4Address 變數上的 getHostName() 只比對 InetAddress 會漏掉
    @ArchTest
    static final ArchRule no_name_service_lookups = noClasses()
            .should()
            .callMethodWhere(target(owner(assignableTo(InetAddress.class)))
                    .and(target(nameMatching("getHostName|getCanonicalHostName|getByName|getAllByName"))))
            .because(
                    "name lookups block the calling thread for as long as the resolver takes, "
                            + "and the owner of an IP address controls how slow its reverse DNS answers; parse literals with InetAddresses.forString");

    // 確保 production code 只使用 Jackson 3，避免 Boot 4 的 Jackson 3 mapper 與 Jackson 2 mapper 混用
    @ArchTest
    static final ArchRule production_code_uses_jackson3_only = noClasses()
            .should()
            .dependOnClassesThat()
            .resideInAnyPackage("com.fasterxml.jackson.core..", "com.fasterxml.jackson.databind..")
            .because("Boot 4 configures only the Jackson 3 mapper (tools.jackson); "
                    + "com.fasterxml.jackson.annotation is still allowed, Jackson 3 keeps using it");
}
