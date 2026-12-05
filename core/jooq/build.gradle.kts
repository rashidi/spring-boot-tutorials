import nu.studer.gradle.jooq.JooqEdition
import org.jooq.meta.kotlin.*
import org.springframework.boot.gradle.plugin.SpringBootPlugin

plugins {
    id("zin.rashidi.tutorial-conventions")
    alias(libs.plugins.jooq)
}

version = "0.0.1-SNAPSHOT"

dependencies {
    jooqGenerator(platform(SpringBootPlugin.BOM_COORDINATES))

    implementation("org.springframework.boot:spring-boot-starter-jooq")
    jooqGenerator(libs.jooq.meta.extensions)
    jooqGenerator("com.mysql:mysql-connector-j")
    runtimeOnly("com.mysql:mysql-connector-j")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.springframework.boot:spring-boot-jooq-test")
    testImplementation("org.springframework.boot:spring-boot-testcontainers")
    testImplementation("org.testcontainers:testcontainers-junit-jupiter")
    testImplementation("org.testcontainers:testcontainers-mysql")
}

jooq {
    version.set(libs.versions.jooq)
    edition.set(JooqEdition.OSS)

    configurations {
        create("main") {

            jooqConfiguration {
                generator {
                    database {
                        name = "org.jooq.meta.extensions.ddl.DDLDatabase"
                        properties {
                            property {
                                key = "scripts"
                                value = "src/main/resources/mysql-schema.sql"
                            }
                        }
                    }
                    target {
                        packageName = "zin.rashidi.boot.jooq"
                    }
                    strategy.name = "org.jooq.codegen.DefaultGeneratorStrategy"
                }
            }

        }
    }
}

tutorialConventions {
    coverageExclusions.addAll(
        "zin/rashidi/boot/jooq/DefaultCatalog.class",
        "zin/rashidi/boot/jooq/DefaultSchema.class",
        "zin/rashidi/boot/jooq/Indexes.class",
        "zin/rashidi/boot/jooq/Keys.class",
        "zin/rashidi/boot/jooq/Tables.class",
        "zin/rashidi/boot/jooq/tables/**"
    )
}
