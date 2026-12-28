package org.tabletest.formatter.core;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.io.TempDir;
import org.tabletest.formatter.config.Config;
import org.tabletest.formatter.config.EditorConfigProvider;
import org.tabletest.formatter.config.IndentStyle;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.junit.TypeConverter;
import org.tabletest.reporter.junit.Lines;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Lives in the core test package, not beside {@link EditorConfigProvider} in
 * org.tabletest.formatter.config, so the published spec stays one flat list of features in
 * pipeline order. A published rule in a second package moves the report root up and silently
 * un-matches every name in the reading order — see
 * products/formatter/gotchas/a-second-published-package-restructures-the-spec.md. The test is
 * black-box against the public lookupConfig, so the package it sits in is free to choose.
 */
@DisplayName("Indent configuration")
public class IndentConfigurationTest {

    @TempDir
    Path projectRoot;

    private final EditorConfigProvider provider = new EditorConfigProvider();

    @DisplayName("Reads the indent from .editorconfig, or from the caller")
    @Description("""
            The formatter carries no indent setting of its own. It asks EditorConfig, the
            convention the surrounding project already states. The search starts in the directory
            of the source file and walks up. The indent_style and indent_size it finds become the
            style and the size the Indentation feature applies.

            A file that sets only one of them leaves the caller's default in force for the other,
            except that tabs with no size are one tab. Anything else the search cannot use leaves
            both defaults in force. A broken .editorconfig never fails a build.

            Each row writes the file it shows into a temporary project with one Java source file.
            An indent takes the form style:number of characters.
            """)
    @TableTest("""
        Scenario                         | Config file lines                                                      | Sits     | Caller's default | Indent used?
        Two-space Java indent            | ['root = true', '[*.java]', 'indent_style = space', 'indent_size = 2'] | BESIDE   | space:4          | space:2
        Tabs, one per level              | ['root = true', '[*.java]', 'indent_style = tab', 'indent_size = 1']   | BESIDE   | space:4          | tab:1
        Setting from a parent            | ['root = true', '[*.java]', 'indent_style = tab', 'indent_size = 1']   | ANCESTOR | space:4          | tab:1
        A file that ends the search      | ['root = true']                                                        | BESIDE   | space:4          | space:4
        A style but no size              | ['root = true', '[*.java]', 'indent_style = tab']                      | BESIDE   | space:4          | tab:1
        A style where no indent is asked | ['root = true', '[*.java]', 'indent_style = tab']                      | BESIDE   | space:0          | tab:0
        A size but no style              | ['root = true', '[*.java]', 'indent_size = 2']                         | BESIDE   | tab:1            | tab:1
        A section for other files        | ['root = true', '[*.kt]', 'indent_style = tab', 'indent_size = 1']     | BESIDE   | space:4          | space:4
        No .editorconfig at all          | []                                                                     | NOWHERE  | space:4          | space:4
        A file that cannot be read       | ['this is not valid editorconfig', '[unclosed section']                | BESIDE   | space:4          | space:4
        Caller asking for no indent      | []                                                                     | NOWHERE  | space:0          | space:0
        """)
    void resolvesTheIndentForASourceFile(
            @Lines List<String> configFileLines, ConfigFileLocation sits, Config callersDefault, Config indentUsed)
            throws IOException {

        Path sourceFile = sourceFileIn(sits, configFileLines);

        assertThat(provider.lookupConfig(sourceFile, callersDefault)).isEqualTo(indentUsed);
    }

    @DisplayName("Fills the indent with as many tabs as fit")
    @Description("""
            EditorConfig gives indent_size and tab_width as a number of columns. The file sets
            indent_style = tab for every row. A blank cell is a property that the file does not set.
            The caller's default is four spaces.
            """)
    @TableTest("""
        Scenario                         | indent_size | tab_width | Tabs? | Spaces after the tabs?
        No size                          |             | {'', 8}   | 1     | 0
        The size of a tab                | tab         | {'', 8}   | 1     | 0
        One tab wide by default          | {1, 4, 8}   |           | 1     | 0
        As wide as a tab                 | 4           | 4         | 1     | 0
        Two tabs wide                    | 8           | 4         | 2     | 0
        Wider than a tab, but not by two | 6           | 4         | 1     | 2
        Narrower than a tab              | 4           | 8         | 0     | 4
        No indent                        | 0           | {'', 4}   | 0     | 0
        A tab width that is no width     | 4           | {0, wide} | 1     | 0
        """)
    void fillsTheIndentWithTabs(String indentSize, String tabWidth, int tabs, int spaces) throws IOException {
        Path sourceFile = sourceFileIn(
                ConfigFileLocation.BESIDE,
                List.of(
                        "[*.java]",
                        "indent_style = tab",
                        setting("indent_size", indentSize),
                        setting("tab_width", tabWidth)));

        assertThat(provider.lookupConfig(sourceFile, Config.SPACES_4).indent())
                .isEqualTo("\t".repeat(tabs) + " ".repeat(spaces));
    }

    @DisplayName("Reads an indent of spaces that is one tab wide")
    @Description("The file sets indent_style = space and indent_size = tab. The caller's default is four spaces.")
    @TableTest("""
        Scenario     | tab_width | Spaces?
        A tab width  | 3         | 3
        No tab width |           | 4
        """)
    void readsSpacesOfOneTabWidth(String tabWidth, int spaces) throws IOException {
        Path sourceFile = sourceFileIn(
                ConfigFileLocation.BESIDE,
                List.of("[*.java]", "indent_style = space", "indent_size = tab", setting("tab_width", tabWidth)));

        assertThat(provider.lookupConfig(sourceFile, Config.SPACES_4).indent()).isEqualTo(" ".repeat(spaces));
    }

    private static String setting(String property, String value) {
        return value == null || value.isEmpty() ? "" : property + " = " + value;
    }

    /** Where a project keeps the .editorconfig that governs a source file. */
    enum ConfigFileLocation {
        BESIDE,
        ANCESTOR,
        NOWHERE
    }

    /**
     * Writes a Java source file into the temporary project, with the given .editorconfig lines
     * in the place named. The project root always carries a bare stopper, so the search cannot
     * walk out into the real filesystem and read whatever this machine happens to have.
     */
    private Path sourceFileIn(ConfigFileLocation sits, List<String> configFileLines) throws IOException {
        Files.writeString(projectRoot.resolve(".editorconfig"), "root = true\n");
        Path module = Files.createDirectories(projectRoot.resolve("module"));
        Path sourceDir = Files.createDirectories(module.resolve("src"));

        switch (sits) {
            case BESIDE -> writeConfigFile(sourceDir, configFileLines);
            case ANCESTOR -> writeConfigFile(module, configFileLines);
            case NOWHERE -> {}
        }
        return Files.writeString(sourceDir.resolve("Test.java"), "class Test {}\n");
    }

    private void writeConfigFile(Path directory, List<String> lines) throws IOException {
        Files.writeString(directory.resolve(".editorconfig"), String.join("\n", lines) + "\n");
    }

    @TypeConverter
    public static Config parseIndent(String value) {
        String[] parts = value.split(":");
        return new Config(IndentStyle.valueOf(parts[0].toUpperCase()), Integer.parseInt(parts[1]));
    }
}
