plugins {
    java
    id("com.google.protobuf") version "0.10.0"
}

group = "com.nomnom"
version = "0.0.1-SNAPSHOT"

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("io.grpc:grpc-stub:1.65.1")
    implementation("io.grpc:grpc-protobuf:1.65.1")

    compileOnly("javax.annotation:javax.annotation-api:1.3.2")

    compileOnly("jakarta.annotation:jakarta.annotation-api:2.1.1")

}

protobuf {
    protoc {
        artifact = "com.google.protobuf:protoc:3.25.3"
    }
    plugins {
        maybeCreate("grpc").artifact = "io.grpc:protoc-gen-grpc-java:1.65.1"
    }
    generateProtoTasks {
        all().forEach { task ->
            task.plugins {
                maybeCreate("grpc")
            }
        }
    }
}