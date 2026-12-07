# Spotless Integration Samples

Standalone sample projects that demonstrate and verify the official Spotless integration
for the TableTest Formatter.

These projects use the **native Spotless DSL** (`tableTestFormatter()` / `<tableTestFormatter>`).

## Samples

| Sample | Minimum Spotless version | Current version pin |
|--------|-------------------------|---------------------|
| [`gradle-sample/`](gradle-sample/) | Gradle plugin 8.4.0 | [Gradle properties](gradle-sample/gradle.properties) |
| [`maven-sample/`](maven-sample/) | Maven plugin 3.4.0 | [Maven POM](maven-sample/pom.xml) |

Both samples include Java and Kotlin test files with `@TableTest` annotations, and standalone `.table` files.

## Prerequisites

- Java 17+
- For Gradle sample: use the included Gradle wrapper
- For Maven sample: use the included Maven wrapper

## Running the Gradle sample

```bash
cd gradle-sample

# Verify already-formatted files are recognised as correct (idempotency)
./gradlew spotlessCheck

# To test the full format cycle: introduce violations, then apply
./reset-for-demo.sh
./gradlew spotlessCheck    # FAILS — violations detected
./gradlew spotlessApply    # formats the tables
./gradlew spotlessCheck    # PASSES — idempotent
```

## Running the Maven sample

```bash
cd maven-sample

# Verify already-formatted files are recognised as correct (idempotency)
./mvnw spotless:check

# To test the full format cycle: introduce violations, then apply
./reset-for-demo.sh
./mvnw spotless:check      # FAILS — violations detected
./mvnw spotless:apply      # formats the tables
./mvnw spotless:check      # PASSES — idempotent
```

## What is being tested

CI runs `./samples/smoke-test.sh minimum` with the versions in
[`smoke-versions.env`](smoke-versions.env). The script applies the minimum build
tool pins to copies of the sample wrappers. CI runs
`./samples/smoke-test.sh current` with the checked-in wrappers and sample dependencies.

1. **Idempotency** — `spotlessCheck` passes on correctly-formatted files
2. **Violation detection** — `spotlessCheck` fails when tables are unformatted
3. **Formatting** — `spotlessApply` aligns table columns correctly
4. Both **Java** and **Kotlin** source files are handled

Run `python3 samples/update-readme-versions.py` from the repository root after
changing a version pin. The script updates the [main README table](../README.md#requirements).
