plugins {
    // trick: for the same plugin versions in all sub-modules
    alias(libs.plugins.androidKotlinMultiplatformLibrary).apply(false)
    alias(libs.plugins.kotlinMultiplatform).apply(false)
    alias(libs.plugins.kotlinSerialization).apply(false)
}

fun gradlePropertyOrEnvironmentVariable(name: String) = ((project.findProperty(name) ?: System.getenv(name)) as? String)?.ifBlank { null }

val signingKeyAsciiArmored = gradlePropertyOrEnvironmentVariable("SIGNING_KEY")
val signingKeyPassword = gradlePropertyOrEnvironmentVariable("SIGNING_PASSWORD")
if (signingKeyAsciiArmored != null) {
    subprojects {
        plugins.withType<SigningPlugin> {
            configure<SigningExtension> {
                useInMemoryPgpKeys(signingKeyAsciiArmored, signingKeyPassword)
                sign(extensions.getByType<PublishingExtension>().publications)
            }
        }
    }
}

val sonatypeUsername = gradlePropertyOrEnvironmentVariable("SONATYPE_USERNAME")
val sonatypePassword = gradlePropertyOrEnvironmentVariable("SONATYPE_PASSWORD")
subprojects {
    plugins.withType<MavenPublishPlugin> {
        configure<PublishingExtension> {
            repositories {
                maven {
                    name = "oss"
                    val releasesRepoUrl = uri("https://ossrh-staging-api.central.sonatype.com/service/local/staging/deploy/maven2/")
                    val snapshotsRepoUrl = uri("https://central.sonatype.com/repository/maven-snapshots/")
                    url = if (version.toString().endsWith("-SNAPSHOT")) snapshotsRepoUrl else releasesRepoUrl

                    credentials {
                        username = sonatypeUsername
                        password = sonatypePassword
                    }
                }
            }
        }
    }
}

val checkPublishingSecrets = tasks.register("checkPublishingSecrets") {
    val missingSecrets =
        mapOf(
            "SIGNING_KEY" to signingKeyAsciiArmored,
            "SIGNING_PASSWORD" to signingKeyPassword,
            "SONATYPE_USERNAME" to sonatypeUsername,
            "SONATYPE_PASSWORD" to sonatypePassword,
        ).filterValues { it == null }.keys.joinToString()
    doLast {
        check(missingSecrets.isEmpty()) { "Publishing needs these Gradle properties or environment variables: $missingSecrets" }
    }
}
subprojects {
    tasks.withType<PublishToMavenRepository>().configureEach {
        dependsOn(checkPublishingSecrets)
    }
    tasks.withType<Sign>().configureEach {
        mustRunAfter(checkPublishingSecrets)
    }
}
