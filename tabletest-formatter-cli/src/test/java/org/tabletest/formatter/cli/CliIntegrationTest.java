package org.tabletest.formatter.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.URISyntaxException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Objects;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * End-to-end integration tests for the CLI.
 * Tests actual file system operations and CLI execution.
 */
class CliIntegrationTest {

    private static final String UNFORMATTED_DIR = "cli-test-data/unformatted";
    private static final String FORMATTED_DIR = "cli-test-data/formatted";

    @Test
    void shouldFormatUnformattedFiles(@TempDir Path tempDir) throws IOException, URISyntaxException {
        // Given: unformatted file in temp directory
        Path testFile = tempDir.resolve("SimpleTest.java");
        copyUnformattedFile(testFile);

        // When: applying formatting
        int exitCode = executeCliApplyMode(tempDir);

        // Then: file is formatted and exit code is 0
        assertThat(exitCode).isZero();
        assertThat(actualContent(testFile)).isEqualTo(expectedContent(testFile));
    }

    @Test
    void shouldDetectAlreadyFormattedFiles(@TempDir Path tempDir) throws IOException, URISyntaxException {
        // Given: already formatted file
        Path testFile = tempDir.resolve("SimpleTest.java");
        copyFormattedFile(testFile);

        // When: running in check mode
        int exitCode = executeCliCheckMode(tempDir);

        // Then: exit code is 0 (no changes needed)
        assertThat(exitCode).isZero();

        // And: file is unchanged
        assertThat(actualContent(testFile)).isEqualTo(expectedContent(testFile));
    }

    @Test
    void shouldDetectUnformattedFilesInCheckMode(@TempDir Path tempDir) throws IOException, URISyntaxException {
        // Given: unformatted file
        Path testFile = tempDir.resolve("SimpleTest.java");
        copyUnformattedFile(testFile);
        String originalContent = actualContent(testFile);

        // When: running in check mode
        int exitCode = executeCliCheckMode(tempDir);

        // Then: exit code is 1 (changes needed)
        assertThat(exitCode).isEqualTo(1);

        // And: file is unchanged
        assertThat(actualContent(testFile)).isEqualTo(originalContent);
    }

    @Test
    void shouldHandleMultipleTablesInOneFile(@TempDir Path tempDir) throws IOException, URISyntaxException {
        // Given: Kotlin file with multiple @TableTest annotations
        Path testFile = tempDir.resolve("MultiTableTest.kt");
        copyUnformattedFile(testFile);

        // When: applying formatting
        int exitCode = executeCliApplyMode(tempDir);

        // Then: all tables are formatted
        assertThat(exitCode).isZero();
        assertThat(actualContent(testFile)).isEqualTo(expectedContent(testFile));
    }

    @Test
    void shouldFormatMixedFileTypes(@TempDir Path tempDir) throws IOException, URISyntaxException {
        // Given: directory with .java, .kt, and .table files
        Path javaFile = tempDir.resolve("SimpleTest.java");
        Path kotlinFile = tempDir.resolve("MultiTableTest.kt");
        Path tableFile = tempDir.resolve("data.table");
        copyUnformattedFile(javaFile);
        copyUnformattedFile(kotlinFile);
        copyUnformattedFile(tableFile);

        // When: formatting directory
        int exitCode = executeCliApplyMode(tempDir);

        // Then: all files are formatted
        assertThat(exitCode).isZero();
        assertThat(actualContent(javaFile)).isEqualTo(expectedContent(javaFile));
        assertThat(actualContent(kotlinFile)).isEqualTo(expectedContent(kotlinFile));
        assertThat(actualContent(tableFile)).isEqualTo(expectedContent(tableFile));
    }

    @Test
    void shouldHandleNestedDirectories(@TempDir Path tempDir) throws IOException, URISyntaxException {
        // Given: nested directory structure
        Path subDir = tempDir.resolve("src/test/java");
        Files.createDirectories(subDir);
        Path nestedFile = subDir.resolve("SimpleTest.java");
        Path rootFile = tempDir.resolve("data.table");
        copyUnformattedFile(nestedFile);
        copyUnformattedFile(rootFile);

        // When: formatting root directory
        int exitCode = executeCliApplyMode(tempDir);

        // Then: files in all subdirectories are formatted
        assertThat(exitCode).isZero();
        assertThat(actualContent(nestedFile)).isEqualTo(expectedContent(nestedFile));
        assertThat(actualContent(rootFile)).isEqualTo(expectedContent(rootFile));
    }

    @Test
    void shouldHandleDeepIndentation(@TempDir Path tempDir) throws IOException, URISyntaxException {
        // Given: file with deeply nested classes (12+ spaces)
        Path testFile = tempDir.resolve("DeepIndentationTest.java");
        copyUnformattedFile(testFile);

        // When: applying formatting
        int exitCode = executeCliApplyMode(tempDir);

        // Then: file is formatted with correct deep indentation
        assertThat(exitCode).isZero();
        assertThat(actualContent(testFile)).isEqualTo(expectedContent(testFile));
    }

    @Test
    void shouldHandleTabIndentation(@TempDir Path tempDir) throws IOException, URISyntaxException {
        // Given: file with tab-based indentation
        Path testFile = tempDir.resolve("TabIndentationTest.java");
        copyUnformattedFile(testFile);

        // When: applying formatting
        int exitCode = executeCliApplyMode(tempDir);

        // Then: tabs preserved in base indentation, spaces added as indent characters
        assertThat(exitCode).isZero();
        assertThat(actualContent(testFile)).isEqualTo(expectedContent(testFile));
    }

    @Test
    void shouldHandleShallowIndentation(@TempDir Path tempDir) throws IOException, URISyntaxException {
        // Given: file with 2-space indentation
        Path testFile = tempDir.resolve("ShallowIndentationTest.java");
        copyUnformattedFile(testFile);

        // When: applying formatting
        int exitCode = executeCliApplyMode(tempDir);

        // Then: file is formatted with 2-space base indentation
        assertThat(exitCode).isZero();
        assertThat(actualContent(testFile)).isEqualTo(expectedContent(testFile));
    }

    @Test
    void shouldHandleVariedWhitespace(@TempDir Path tempDir) throws IOException, URISyntaxException {
        // Given: file with extra whitespace and quotes on separate lines
        Path testFile = tempDir.resolve("VariedWhitespaceTest.java");
        copyUnformattedFile(testFile);

        // When: applying formatting
        int exitCode = executeCliApplyMode(tempDir);

        // Then: file is formatted while preserving whitespace variations
        assertThat(exitCode).isZero();
        assertThat(actualContent(testFile)).isEqualTo(expectedContent(testFile));
    }

    @Test
    void shouldHandleNamedParameters(@TempDir Path tempDir) throws IOException, URISyntaxException {
        // Given: file with named parameter syntax (value = ...)
        Path testFile = tempDir.resolve("NamedParameterTest.java");
        copyUnformattedFile(testFile);

        // When: applying formatting
        int exitCode = executeCliApplyMode(tempDir);

        // Then: file is formatted correctly with named parameters
        assertThat(exitCode).isZero();
        assertThat(actualContent(testFile)).isEqualTo(expectedContent(testFile));
    }

    @Test
    void shouldHandleStringArraySyntax(@TempDir Path tempDir) throws IOException, URISyntaxException {
        // Given: file with string array @TableTest syntax
        Path testFile = tempDir.resolve("StringArrayTest.java");
        copyUnformattedFile(testFile);

        // When: applying formatting
        int exitCode = executeCliApplyMode(tempDir);

        // Then: file is formatted with aligned columns and quote-aligned padding
        assertThat(exitCode).isZero();
        assertThat(actualContent(testFile)).isEqualTo(expectedContent(testFile));
    }

    @Test
    void shouldHandleNestedKotlinClasses(@TempDir Path tempDir) throws IOException, URISyntaxException {
        // Given: Kotlin file with nested classes
        Path testFile = tempDir.resolve("NestedClassTest.kt");
        copyUnformattedFile(testFile);

        // When: applying formatting
        int exitCode = executeCliApplyMode(tempDir);

        // Then: file is formatted with correct indentation for each nesting level
        assertThat(exitCode).isZero();
        assertThat(actualContent(testFile)).isEqualTo(expectedContent(testFile));
    }

    @Test
    void shouldKeepTheLayoutOfGoogleJavaFormatAospStyle(@TempDir Path tempDir) throws IOException, URISyntaxException {
        // Given: a file as google-java-format 2.0.0 writes it in AOSP style, in a project that indents by 4
        Path testFile = tempDir.resolve("GoogleJavaFormatAospStyleTest.java");
        copyUnformattedFile(testFile);
        writeEditorConfigWithIndentSize(tempDir, 4);

        // When: applying formatting
        int exitCode = executeCliApplyMode(tempDir);

        // Then: the columns are aligned, and every line keeps the indent that google-java-format gave it
        assertThat(exitCode).isZero();
        assertThat(actualContent(testFile)).isEqualTo(expectedContent(testFile));

        // And: the formatted file needs no further change
        assertThat(executeCliCheckMode(tempDir)).isZero();
    }

    @Test
    void shouldKeepTheLayoutOfGoogleJavaFormatGoogleStyle(@TempDir Path tempDir)
            throws IOException, URISyntaxException {
        // Given: a file as google-java-format 2.0.0 writes it in Google style, in a project that indents by 2
        Path testFile = tempDir.resolve("GoogleJavaFormatGoogleStyleTest.java");
        copyUnformattedFile(testFile);
        writeEditorConfigWithIndentSize(tempDir, 2);

        // When: applying formatting
        int exitCode = executeCliApplyMode(tempDir);

        // Then: the columns are aligned, and every line keeps the indent that google-java-format gave it
        assertThat(exitCode).isZero();
        assertThat(actualContent(testFile)).isEqualTo(expectedContent(testFile));

        // And: the formatted file needs no further change
        assertThat(executeCliCheckMode(tempDir)).isZero();
    }

    @Test
    void shouldReportAndSkipUnreadableFileAndFormatTheRest(@TempDir Path tempDir)
            throws IOException, URISyntaxException {
        // Given: a non-UTF-8 file (sorted first) alongside a valid unformatted file
        Path badFile = tempDir.resolve("Broken.java");
        Files.write(badFile, new byte[] {(byte) 0xC3, (byte) 0x28});
        Path goodFile = tempDir.resolve("SimpleTest.java");
        copyUnformattedFile(goodFile);

        // When: applying formatting
        int exitCode = executeCliApplyMode(tempDir);

        // Then: the run continues past the unreadable file and reports failure
        assertThat(exitCode).isEqualTo(1);
        assertThat(actualContent(goodFile)).isEqualTo(expectedContent(goodFile));
    }

    @Test
    void shouldPreserveFilePermissionsWhenFormatting(@TempDir Path tempDir) throws IOException, URISyntaxException {
        assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"));

        // Given: an unformatted executable file
        Path testFile = tempDir.resolve("SimpleTest.java");
        copyUnformattedFile(testFile);
        Set<PosixFilePermission> originalPermissions = PosixFilePermissions.fromString("rwxr-xr-x");
        Files.setPosixFilePermissions(testFile, originalPermissions);

        // When: applying formatting
        int exitCode = executeCliApplyMode(tempDir);

        // Then: content is formatted and permissions survive the rewrite
        assertThat(exitCode).isZero();
        assertThat(actualContent(testFile)).isEqualTo(expectedContent(testFile));
        assertThat(Files.getPosixFilePermissions(testFile)).isEqualTo(originalPermissions);
    }

    @Test
    void shouldFormatFileGivenAsBareRelativePath() throws IOException, URISyntaxException {
        // Given: an unformatted file addressed by a single-segment relative path
        Path bareFile = Paths.get("BareRelativePathTest-" + System.nanoTime() + ".java");
        try {
            copyTestFile(UNFORMATTED_DIR, "SimpleTest.java", bareFile);

            // When: applying formatting
            int exitCode = executeCliApplyMode(bareFile);

            // Then: file is formatted and exit code is 0
            assertThat(exitCode).isZero();
            assertThat(actualContent(bareFile)).isEqualTo(readTestFile(FORMATTED_DIR, "SimpleTest.java"));
        } finally {
            Files.deleteIfExists(bareFile);
        }
    }

    @Test
    void shouldReportVersionFromBuild() {
        StringWriter output = new StringWriter();
        CommandLine commandLine = new CommandLine(new TableTestFormatterCli());
        commandLine.setOut(new PrintWriter(output));

        int exitCode = commandLine.execute("--version");

        assertThat(exitCode).isZero();
        assertThat(output.toString().trim())
                .matches("\\d+\\.\\d+\\.\\d+(-[A-Za-z0-9.]+)?")
                .isNotEqualTo("0.1.0-SNAPSHOT");
    }

    private int executeCliApplyMode(Path path) {
        return new CommandLine(new TableTestFormatterCli()).execute(path.toString());
    }

    private int executeCliCheckMode(Path path) {
        return new CommandLine(new TableTestFormatterCli()).execute("--check", path.toString());
    }

    private String expectedContent(Path file) throws URISyntaxException, IOException {
        return readTestFile(FORMATTED_DIR, file.getFileName().toString());
    }

    private void copyUnformattedFile(Path destination) throws IOException, URISyntaxException {
        String fileName = destination.getFileName().toString();
        copyTestFile(UNFORMATTED_DIR, fileName, destination);
    }

    private void copyFormattedFile(Path destination) throws IOException, URISyntaxException {
        String fileName = destination.getFileName().toString();
        copyTestFile(FORMATTED_DIR, fileName, destination);
    }

    private void writeEditorConfigWithIndentSize(Path directory, int indentSize) throws IOException {
        Files.writeString(
                directory.resolve(".editorconfig"),
                "root = true\n\n[*.java]\nindent_style = space\nindent_size = " + indentSize + "\n");
    }

    private String actualContent(Path file) throws IOException {
        return Files.readString(file);
    }

    private void copyTestFile(String sourceDir, String fileName, Path destination)
            throws IOException, URISyntaxException {
        String content = readTestFile(sourceDir, fileName);
        Files.writeString(destination, content);
    }

    private String readTestFile(String directory, String fileName) throws URISyntaxException, IOException {
        Path resourcePath =
                Paths.get(Objects.requireNonNull(getClass().getClassLoader().getResource(directory + "/" + fileName))
                        .toURI());
        return Files.readString(resourcePath);
    }
}
