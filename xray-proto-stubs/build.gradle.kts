plugins { `java-library` }

java { toolchain { languageVersion.set(JavaLanguageVersion.of(21)) } }

repositories { mavenCentral() }

dependencies {
    api("com.google.protobuf:protobuf-java:3.25.5")
    api("io.grpc:grpc-stub:1.66.0")
    api("io.grpc:grpc-protobuf:1.66.0")
    compileOnly("javax.annotation:javax.annotation-api:1.3.2")
}
