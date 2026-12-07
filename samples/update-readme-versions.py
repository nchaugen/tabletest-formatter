"""Render the formatter README's version table from the smoke test pins."""

import argparse
from pathlib import Path
import re
import xml.etree.ElementTree as ET


SAMPLES = Path(__file__).resolve().parent
README = SAMPLES.parent / "README.md"
BEGIN = "<!-- BEGIN generated smoke versions -->"
END = "<!-- END generated smoke versions -->"


def read_pins(path):
    return dict(
        line.strip().split("=", 1)
        for line in path.read_text(encoding="utf-8").splitlines()
        if line.strip() and not line.lstrip().startswith(("#", "!"))
    )


def distribution_version(path, name):
    url = read_pins(path)["distributionUrl"]
    match = re.search(rf"/{name}-([^/]+)-bin\.zip$", url)
    if match is None:
        raise ValueError(f"Cannot read the {name} version from {path}")
    return match[1]


def render_table():
    baseline = read_pins(SAMPLES / "smoke-versions.env")
    gradle_sample = SAMPLES / "gradle-sample"
    maven_sample = SAMPLES / "maven-sample"
    gradle = read_pins(gradle_sample / "gradle.properties")
    maven = ET.parse(maven_sample / "pom.xml").find("{*}properties")
    maven_spotless = maven.find("{*}spotless.version").text
    maven_kotlin = maven.find("{*}kotlin.version").text

    gradle_version = distribution_version(
        gradle_sample / "gradle/wrapper/gradle-wrapper.properties", "gradle"
    )
    maven_version = distribution_version(
        maven_sample / ".mvn/wrapper/maven-wrapper.properties", "apache-maven"
    )
    rows = [
        ("Build JDK", baseline["MINIMUM_JAVA"], baseline["CURRENT_JAVA"]),
        ("Spotless Gradle plugin", baseline["MINIMUM_SPOTLESS_GRADLE"], gradle["spotlessVersion"]),
        ("Spotless Maven plugin", baseline["MINIMUM_SPOTLESS_MAVEN"], maven_spotless),
        ("Kotlin Gradle plugin", baseline["MINIMUM_KOTLIN"], gradle["kotlinVersion"]),
        ("Kotlin Maven plugin", baseline["MINIMUM_KOTLIN"], maven_kotlin),
        ("Gradle", baseline["MINIMUM_GRADLE"], gradle_version),
        ("Maven", baseline["MINIMUM_MAVEN"], maven_version),
    ]
    lines = ["| Component | Minimum Spotless | Current samples |", "|---|---|---|"]
    lines.extend(f"| {component} | {minimum} | {current} |" for component, minimum, current in rows)
    return "\n".join(lines)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check", action="store_true", help="Fail if the table is out of date.")
    args = parser.parse_args()

    original = README.read_text(encoding="utf-8")
    start = original.index(BEGIN) + len(BEGIN)
    end = original.index(END, start)
    updated = f"{original[:start]}\n\n{render_table()}\n\n{original[end:]}"
    if updated == original:
        return
    if args.check:
        parser.exit(1, "Run python3 samples/update-readme-versions.py to refresh the README table.\n")
    README.write_text(updated, encoding="utf-8")


if __name__ == "__main__":
    main()
