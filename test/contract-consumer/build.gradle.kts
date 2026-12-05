import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
    id("zin.rashidi.tutorial-conventions")
}

version = "0.0.1-SNAPSHOT"

dependencies {
    testImplementation(platform(libs.stubborn.contract.dependencies))
    testRuntimeOnly(platform(libs.stubborn.contract.dependencies))

    implementation("org.springframework.boot:spring-boot-starter-restclient")
    testImplementation("org.springframework.boot:spring-boot-starter-restclient-test")
    testImplementation("sh.stubborn:stubborn-contract-starter-stub-runner")
    testImplementation(project(path = ":test:contract-producer", configuration = "stubs"))
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}
