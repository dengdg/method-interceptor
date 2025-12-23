import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import org.gradle.kotlin.dsl.annotationProcessor
import org.gradle.kotlin.dsl.compileOnly
import org.jetbrains.intellij.platform.gradle.tasks.PrepareSandboxTask

plugins {
    id("java")
    id("org.jetbrains.kotlin.jvm") version "2.1.0"
    id("org.jetbrains.intellij.platform") version "2.7.1"
    // 正确声明 Shadow 插件（必须带 id 和 version）
    id("com.github.johnrengelman.shadow") version "8.1.1"
}

group = "com.zach"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

// Configure IntelliJ Platform Gradle Plugin
// Read more: https://plugins.jetbrains.com/docs/intellij/tools-intellij-platform-gradle-plugin.html
dependencies {
    intellijPlatform {
        create("IC", "2025.1.4.1")
        testFramework(org.jetbrains.intellij.platform.gradle.TestFrameworkType.Platform)

        // Add necessary plugin dependencies for compilation here, example:
        // bundledPlugin("com.intellij.java")
        bundledPlugin("com.intellij.java") // 依赖 Java 插件
//        bundledPlugin("com.intellij.java-impl") // 依赖 Java 实现模块
//        bundledPlugin("com.intellij.platform-api") // 依赖平台 API
//        bundledPlugin("com.intellij.platform-impl") // 依赖平台实现模块
    }

    // ByteBuddy 核心依赖
//    implementation("net.bytebuddy:byte-buddy:1.14.12")
//    implementation("net.bytebuddy:byte-buddy-agent:1.14.12")
    // https://mvnrepository.com/artifact/net.bytebuddy/byte-buddy
    implementation("net.bytebuddy:byte-buddy:1.17.7")
    // https://mvnrepository.com/artifact/net.bytebuddy/byte-buddy-agent
    testImplementation("net.bytebuddy:byte-buddy-agent:1.17.7")

    // 配置文件解析（可选，用于 JSON 配置）
    implementation("com.fasterxml.jackson.core:jackson-databind:2.15.3")
    implementation("org.projectlombok:lombok:1.18.38")
    // SnakeYAML：YAML解析库
    implementation("org.yaml:snakeyaml:2.2")
    implementation("androidx.room:room-compiler:2.8.4")

    compileOnly("org.projectlombok:lombok:1.18.30")
    annotationProcessor("org.projectlombok:lombok:1.18.30")

    // hutool-all
    implementation("cn.hutool:hutool-all:5.8.40")

}
//
//// 1. 分离源码：定义Agent和Plugin的sourceSet
//sourceSets {
//    // Agent专属源码（仅包含agent目录）
//    create("agent") {
//        java {
//            srcDir("src/main/java/com/zach/agent")
//            // 包含共享的config、core目录（Agent需要用到的配置/核心逻辑）
//            srcDirs("src/main/java/com/zach/config", "src/main/java/com/zach/core")
//        }
//        resources {
//            srcDir("src/main/resources") // 共享资源
//        }
//    }
//
//    // Plugin专属源码（包含plugin、ui、config、core）
//    main {
//        java {
//            // 排除agent目录（避免Plugin打包Agent代码）
//            exclude("com/zach/agent/**")
//        }
//    }
//}


// 配置 Java Agent 打包（Shadow 插件）


intellijPlatform {
    pluginConfiguration {
        ideaVersion {
            sinceBuild = "251"
        }

        changeNotes = """
            Initial version
        """.trimIndent()
    }
}


tasks.named<ShadowJar>("shadowJar") {

    archiveBaseName.set("method-interceptor-agent")
    archiveClassifier.set("")
    archiveVersion.set("")

    manifest {
//        attributes(
//            "Premain-Class" to "com.zach.agent.InterceptorAgent", "Can-Redefine-Classes" to "true"
//        )
        attributes(
            "Manifest-Version" to "1.0",
            "Premain-Class" to "com.zach.agent.InterceptorAgent",
            "Agent-Class" to "com.zach.agent.InterceptorAgent", // 新增动态加载的核心属性
            "Can-Redefine-Classes" to "true",
            "Can-Retransform-Classes" to "true"
        )
    }


    from(sourceSets.main.get().output)

    // 2. 关键修正：通过 project.configurations 引用项目全局依赖配置
    // 显式指定 Configuration 类型，避免类型推断错误
    val runtimeClasspathConfig = project.configurations.getByName<Configuration>("runtimeClasspath")
    runtimeClasspathConfig.forEach { file ->
        from(zipTree(file)) {
            // 排除依赖包中的签名文件，避免打包冲突
            exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA")
        }
    }


}

//
//// 3. ShadowJar打包Agent（同之前的配置）
//tasks.named<ShadowJar>("shadowJar") {
//    from(sourceSets["agent"].output)
//    archiveBaseName.set("method-interceptor-agent")
//    archiveClassifier.set("")
//    archiveVersion.set("")
//    manifest {
//        attributes(
//            "Manifest-Version" to "1.0",
//            "Premain-Class" to "com.zach.agent.InterceptorAgent",
//            "Can-Redefine-Classes" to "true",
//            "Can-Retransform-Classes" to "true"
//        )
//    }
//    configurations = listOf(configurations["agentImplementation"])
//    exclude("META-INF/*.SF", "META-INF/*.DSA", "META-INF/*.RSA", "META-INF/MANIFEST.MF")
//    dependsOn(sourceSets["agent"].classesTaskName)
//}
//
//// 4. 关键：将Agent JAR复制到插件的resources目录
//tasks.register<Copy>("copyAgentToResources") {
val copyAgentToResources = tasks.register<Copy>("copyAgentToResources") {
    dependsOn(tasks.named("shadowJar"))
    from(tasks.named<ShadowJar>("shadowJar").get().archiveFile)
    into("src/main/resources/agent") // 复制到插件资源的agent目录
    rename { "method-interceptor-agent.jar" } // 固定文件名，方便插件读取
}

//
//// 5. 让插件打包任务依赖于复制Agent的任务
//tasks.named("processResources") {
//    dependsOn(tasks.named("copyAgentToResources"))
//}

//// 7. 沙箱运行时，将Agent JAR放到插件沙箱目录（可选，方便调试）
tasks.named<PrepareSandboxTask>("prepareSandbox") {
    from(tasks.named<ShadowJar>("shadowJar").get().archiveFile) {
        into("${pluginName.get()}/agent")
    }
}

tasks {

    build {
//        dependsOn(shadowJar)
//        dependsOn(copyAgentToResources)
        dependsOn(copyAgentToResources)
        dependsOn(prepareSandbox)
    }

//    named("runIde") {
//        dependsOn(build)
//    }

    runIde {
        dependsOn(build)


        // 添加该类内容，执行时，Info日志也不会输出在Console中，只有WARN、ERROR类型的日志才会在Console中展示
//        jvmArgs("-Didea.consoles.logger.level=INFO")
//        jvmArgs("-Didea.log.level=INFO")

    }

    // Set the JVM compatibility versions
    withType<JavaCompile> {
        sourceCompatibility = "17"
        targetCompatibility = "17"
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}
