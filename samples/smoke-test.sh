#!/usr/bin/env bash
# Smoke test for both Spotless integration samples.
# Mirrors the steps documented in README.md.
#
# Usage: ./smoke-test.sh [current|minimum]

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

profile="${1:-current}"
samples_dir="$SCRIPT_DIR"
gradle=(./gradlew --no-daemon -q)
maven=(./mvnw -q)

case "$profile" in
    current) ;;
    minimum)
        source "$SCRIPT_DIR/smoke-versions.env"
        samples_dir="$(mktemp -d "${TMPDIR:-/tmp}/tabletest-smoke.XXXXXX")"
        trap 'rm -rf -- "$samples_dir"' EXIT
        cp -R "$SCRIPT_DIR/gradle-sample" "$SCRIPT_DIR/maven-sample" "$samples_dir"

        printf 'distributionUrl=https://services.gradle.org/distributions/gradle-%s-bin.zip\n' \
            "$MINIMUM_GRADLE" > "$samples_dir/gradle-sample/gradle/wrapper/gradle-wrapper.properties"
        printf 'distributionUrl=https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/%s/apache-maven-%s-bin.zip\n' \
            "$MINIMUM_MAVEN" "$MINIMUM_MAVEN" > "$samples_dir/maven-sample/.mvn/wrapper/maven-wrapper.properties"

        gradle+=("-PspotlessVersion=$MINIMUM_SPOTLESS_GRADLE" "-PkotlinVersion=$MINIMUM_KOTLIN")
        maven+=("-Dspotless.version=$MINIMUM_SPOTLESS_MAVEN" "-Dkotlin.version=$MINIMUM_KOTLIN")
        ;;
    *)
        printf 'Usage: %s [current|minimum]\n' "$0" >&2
        exit 2
        ;;
esac

ok()        { printf '  ✅  %s\n' "$1"; }
fail_step() { printf '  ❌  %s\n' "$1" >&2; exit 1; }

expect_success() {
    local description="$1"; shift
    if "$@"; then
        ok "$description"
    else
        fail_step "$description"
    fi
}

expect_failure() {
    local description="$1"; shift
    if "$@" > /dev/null 2>&1; then
        fail_step "Expected failure but got success: $description"
    else
        ok "$description"
    fi
}

# ──────────────────────────────────────────────────────────────────────────────
printf '\nGradle sample (%s)\n' "$profile"
printf '%.0s─' {1..40}; echo
cd "$samples_dir/gradle-sample"

expect_success "spotlessCheck passes on formatted files (idempotency)" \
    "${gradle[@]}" spotlessCheck

./reset-for-demo.sh > /dev/null

expect_failure "spotlessCheck detects violations after reset" \
    "${gradle[@]}" spotlessCheck

expect_success "spotlessApply formats successfully" \
    "${gradle[@]}" spotlessApply

expect_success "spotlessCheck passes after apply (idempotent)" \
    "${gradle[@]}" spotlessCheck

# ──────────────────────────────────────────────────────────────────────────────
printf '\nMaven sample (%s)\n' "$profile"
printf '%.0s─' {1..40}; echo
cd "$samples_dir/maven-sample"

expect_success "spotless:check passes on formatted files (idempotency)" \
    "${maven[@]}" spotless:check

./reset-for-demo.sh > /dev/null

expect_failure "spotless:check detects violations after reset" \
    "${maven[@]}" spotless:check

expect_success "spotless:apply formats successfully" \
    "${maven[@]}" spotless:apply

expect_success "spotless:check passes after apply (idempotent)" \
    "${maven[@]}" spotless:check

# ──────────────────────────────────────────────────────────────────────────────
printf '\nAll smoke tests passed ✅\n\n'
