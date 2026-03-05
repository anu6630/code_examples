plugins {
    kotlin("jvm") version "1.9.20"
    kotlin("plugin.allopen") version "1.9.20"
    id("me.champeau.jmh") version "0.7.3"
}

allOpen {
    annotation("org.openjdk.jmh.annotations.State")
}

repositories {
    mavenCentral()
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

dependencies {
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")
}

// JMH: profile via -PjmhProfile=low|high (default = default)
val jmhProfile = findProperty("jmhProfile")?.toString() ?: "default"

jmh {
    fork = 5
    warmupIterations = 3
    iterations = 5
    benchmarkMode = listOf("thrpt")
    resultFormat = "JSON"
    when (jmhProfile) {
        "low" -> {
            resultsFile.set(project.file("build/reports/jmh/results-low.json"))
            jvmArgs.addAll(listOf("-Xmx512m", "-XX:ActiveProcessorCount=1"))
        }
        "high" -> {
            resultsFile.set(project.file("build/reports/jmh/results-high.json"))
            jvmArgs.addAll(listOf("-Xmx4g", "-XX:ActiveProcessorCount=4"))
        }
        else -> {
            resultsFile.set(project.file("build/reports/jmh/results.json"))
        }
    }
}

// Run JMH with low-res profile (subprocess)
tasks.register("jmhLowRes") {
    group = "verification"
    description = "Runs JMH with low resource profile (512m heap, 1 CPU)."
    doLast {
        exec {
            commandLine(File(project.rootProject.projectDir, "gradlew").absolutePath, "jmh", "-PjmhProfile=low", "--no-daemon")
            isIgnoreExitValue = false
        }
        println("Low Resource Results: build/reports/jmh/results-low.json")
    }
}

// Run JMH with high-res profile (subprocess)
tasks.register("jmhHighRes") {
    group = "verification"
    description = "Runs JMH with high resource profile (4g heap, 4 CPUs)."
    doLast {
        exec {
            commandLine(File(project.rootProject.projectDir, "gradlew").absolutePath, "jmh", "-PjmhProfile=high", "--no-daemon")
            isIgnoreExitValue = false
        }
        println("High Resource Results: build/reports/jmh/results-high.json")
    }
}

// Run both profiles sequentially
tasks.register("jmhAll") {
    group = "verification"
    description = "Runs JMH benchmarks for both Low and High resource profiles."
    dependsOn("jmhLowRes", "jmhHighRes")
    doLast {
        println("Benchmark run complete.")
        println("Low Resource Results: build/reports/jmh/results-low.json")
        println("High Resource Results: build/reports/jmh/results-high.json")
    }
}
