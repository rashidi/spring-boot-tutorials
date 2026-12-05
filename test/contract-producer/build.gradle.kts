import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
    id("zin.rashidi.tutorial-conventions")
    alias(libs.plugins.stubborn.contract)
}

version = "0.0.1-SNAPSHOT"

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    testImplementation("org.springframework.boot:spring-boot-starter-test")

    testImplementation(platform(libs.stubborn.contract.dependencies))
    testImplementation("sh.stubborn:stubborn-contract-starter-verifier")

    add("contractTestImplementation", platform(SpringBootPlugin.BOM_COORDINATES))
    add("contractTestImplementation", platform(libs.stubborn.contract.dependencies))
}

contracts {
    baseClassForTests.set("zin.rashidi.boot.test.contract.producer.product.ProductContractTests")
    failOnNoContracts.set(false)
}

val stubs = configurations.create("stubs") {
    isCanBeConsumed = true
    isCanBeResolved = false
}

artifacts {
    add("stubs", tasks.named("verifierStubsJar"))
}
