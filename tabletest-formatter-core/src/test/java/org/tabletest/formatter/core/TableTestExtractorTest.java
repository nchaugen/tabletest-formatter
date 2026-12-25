package org.tabletest.formatter.core;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.reporter.junit.Lines;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Table extraction")
class TableTestExtractorTest {

    private final TableTestExtractor extractor = new TableTestExtractor();

    @DisplayName("Extracts a table from a text block or a string array")
    @Description("""
            The formatter reads a table from either form the annotation accepts: a text block, or an
            array of string literals. Java and Kotlin both delimit a text block with three quotes.

            The formatter reads a whole source file. It extracts every annotated table in the
            file, in the order the tables appear. The Table forms column names the form of each
            extracted table.

            The layout of the array does not change what the formatter extracts, so both layouts
            share one row. The String array layout feature covers the layout itself.
            """)
    @TableTest("""
        Scenario                                       | Source lines                                                                                                                        | Table forms?
        Java text block                                | ['@TableTest(\"""', 'name | age', 'Alice | 30', '\""")', 'void test() {}']                                                          | [TEXT_BLOCK]
        Kotlin raw string, content on the opening line | ['@TableTest(\"\"\"\"\"|b', '1|2', '\""")', 'fun test() {}']                                                                        | [TEXT_BLOCK]
        String array, either layout                    | {['@TableTest({"name|age", "Alice|30"})', 'void test() {}'], ['@TableTest({', '"name|age",', '"Alice|30"', '})', 'void test() {}']} | [STRING_ARRAY]
        Two tables in one file                         | ['@TableTest(\"""', 'a | b', '1 | 2', '\""")', '@TableTest({"x|y", "3|4"})']                                                        | [TEXT_BLOCK, STRING_ARRAY]
        No annotated table                             | ['@Test', 'void test() {}']                                                                                                         | []
        """)
    void extractsEachAnnotatedTable(@Lines List<String> sourceLines, List<TableMatch.MatchType> tableForms) {
        assertThat(formsExtractedFrom(sourceLines)).isEqualTo(tableForms);
    }

    @DisplayName("Extracts only a real annotation argument")
    @Description("""
            The formatter leaves alone text that merely looks like an annotated table. It would
            otherwise rewrite the example in a comment, or the fixture a test feeds to a tool.

            The last row holds the same table written for real. The rule is about where the text
            sits, and not about how the author writes it.
            """)
    @TableTest("""
        Scenario                      | Source lines                                                                  | Table forms?
        Inside a line comment         | ['// @TableTest(\"""', '// name | age', '// Alice | 30', '// \""")']          | []
        Inside a block comment        | ['/*', ' * @TableTest(\"""', ' * name | age', ' * \""")', ' */']              | []
        String array inside a comment | ['// @TableTest({"name|age", "Alice|30"})']                                   | []
        Inside a plain string literal | ['@TableTest("name | age\\nAlice | 30")', 'void test() {}']                   | []
        Inside a text-block fixture   | ['var fixture = \"""', '@TableTest(\\\"""', 'name | age', '\\\""")', '\""";'] | []
        On a different annotation     | ['@CsvSource(\"""', 'name, age', 'Alice, 30', '\""")', 'void test() {}']      | []
        Unterminated text block       | ['@TableTest(\"""', 'name | age', 'Alice | 30']                               | []
        The same table, for real      | ['@TableTest(\"""', 'name | age', 'Alice | 30', '\""")', 'void test() {}']    | [TEXT_BLOCK]
        """)
    void extractsOnlyRealAnnotations(@Lines List<String> sourceLines, List<TableMatch.MatchType> tableForms) {
        assertThat(formsExtractedFrom(sourceLines)).isEqualTo(tableForms);
    }

    @DisplayName("Recognises the annotation however it is written")
    @Description("""
            Only the opening line varies below. Every row carries the same two-row text block and
            the same method declaration after it.

            The formatter matches the annotation on its simple name, so any import style works.
            That is a deliberate limitation, because the formatter reads source text and resolves
            no imports. The Any package row states the limitation. The formatter does not read the
            package, so this project's own package, the earlier package, and an unrelated package
            all match. The last row is where the match stops, on the name itself.
            """)
    @TableTest("""
        Scenario                  | Annotation opening                                                                                                                     | Table forms?
        Simple name               | '@TableTest(\"""'                                                                                                                      | [TEXT_BLOCK]
        Named value member        | '@TableTest(value = \"""'                                                                                                              | [TEXT_BLOCK]
        Spaces around parentheses | '@TableTest   (   \"""'                                                                                                                | [TEXT_BLOCK]
        Alongside another member  | '@TableTest(resource = "data.csv", value = \"""'                                                                                       | [TEXT_BLOCK]
        Any package at all        | {'@org.tabletest.junit.TableTest(\"""', '@io.github.nchaugen.tabletest.junit.TableTest(\"""', '@com.example.different.TableTest(\"""'} | [TEXT_BLOCK]
        A longer annotation name  | '@TableTestSource(\"""'                                                                                                                | []
        """)
    void recognisesEveryAnnotationForm(String annotationOpening, List<TableMatch.MatchType> tableForms) {
        List<String> sourceLines = List.of(annotationOpening, "name | age", "Alice | 30", "\"\"\")", "void test() {}");

        assertThat(formsExtractedFrom(sourceLines)).isEqualTo(tableForms);
    }

    /** The form of each table the extractor finds in these lines of source, in source order. */
    private List<TableMatch.MatchType> formsExtractedFrom(List<String> sourceLines) {
        return extractor.findAll(String.join("\n", sourceLines) + "\n").stream()
                .map(TableMatch::matchType)
                .toList();
    }

    @Test
    void shouldExtractSingleTableFromJavaFile() {
        String sourceCode = """
                package com.example;

                import org.tabletest.TableTest;

                class CalculatorTest {
                    @TableTest(\"""
                        a | b | sum
                        1 | 2 | 3
                        5 | 3 | 8
                        \""")
                    void testAddition(int a, int b, int sum) {
                        assertThat(a + b).isEqualTo(sum);
                    }
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(1);
        TableMatch match = matches.get(0);
        String extracted = sourceCode.substring(match.tableContentStart(), match.tableContentEnd());
        String normalized = extracted.stripIndent().strip();
        String expected = """
                a | b | sum
                1 | 2 | 3
                5 | 3 | 8
                """.strip();
        assertThat(normalized).isEqualTo(expected);
        assertThat(match.tableContentStart()).isGreaterThan(0);
        assertThat(match.tableContentEnd()).isGreaterThan(match.tableContentStart());
    }

    @Test
    void shouldExtractKotlinRawStringWithContentOnOpeningLine() {
        // Kotlin raw strings may start content right after the opening delimiter,
        // even with quote characters: """""|b is the delimiter followed by ""|b
        String sourceCode = "class T {\n"
                + "    @TableTest(\"\"\"\"\"|b\n"
                + "        1|2\n"
                + "        \"\"\")\n"
                + "    fun test() {}\n"
                + "}\n";

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(1);
        TableMatch match = matches.get(0);
        String extracted = sourceCode.substring(match.tableContentStart(), match.tableContentEnd());
        assertThat(extracted).isEqualTo("\"\"|b\n        1|2\n        ");
    }

    @Test
    void shouldIgnoreTableTestInStringLiteral() {
        String sourceCode = """
                package com.example;

                import org.tabletest.TableTest;

                class ExampleTest {
                    void demonstrateUsage() {
                        // This is just example code in a string - should NOT be extracted
                        String example = \"""
                            @TableTest(\\\"""
                                x | y
                                1 | 2
                                \\\""")
                            void exampleTest() {}
                            \""";
                    }

                    // This is a REAL annotation - SHOULD be extracted
                    @TableTest(\"""
                        real | data
                        3 | 4
                        \""")
                    void actualTest(int real, int data) {
                        assertThat(real + 1).isEqualTo(data);
                    }
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        // Should find exactly 1 match (the real annotation, not the one in the string)
        assertThat(matches).hasSize(1);
        String extracted = sourceCode.substring(
                matches.get(0).tableContentStart(), matches.get(0).tableContentEnd());
        String normalized = extracted.stripIndent().strip();
        assertThat(normalized).contains("real | data");
        assertThat(normalized).doesNotContain("x | y");
    }

    @Test
    void shouldExtractMultipleTablesFromOneFile() {
        String sourceCode = """
                class MyTest {
                    @TableTest(\"""
                        x | result
                        1 | 2
                        \""")
                    void test1(int x, int result) {}

                    @TableTest(\"""
                        name | age
                        Alice | 30
                        Bob | 25
                        \""")
                    void test2(String name, int age) {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(2);
        assertThat(sourceCode.substring(
                        matches.get(0).tableContentStart(), matches.get(0).tableContentEnd()))
                .contains("x | result");
        assertThat(sourceCode.substring(
                        matches.get(1).tableContentStart(), matches.get(1).tableContentEnd()))
                .contains("name | age");
    }

    @Test
    void shouldHandleNoTables() {
        String sourceCode = """
                class SimpleTest {
                    @Test
                    void normalTest() {
                        assertThat(true).isTrue();
                    }
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).isEmpty();
    }

    @Test
    void shouldIgnoreTableTestInComments() {
        String sourceCode = """
                class MyTest {
                    // This is an example: @TableTest(\"""
                    // x | y
                    // 1 | 2
                    // \""")

                    /*
                     * Another example @TableTest(\"""
                     * a | b
                     * 3 | 4
                     * \""")
                     */

                    @TableTest(\"""
                        real | value
                        5 | 6
                        \""")
                    void actualTest(int real, int value) {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        // Should only find the real annotation, not the ones in comments
        assertThat(matches).hasSize(1);
        assertThat(sourceCode.substring(
                        matches.get(0).tableContentStart(), matches.get(0).tableContentEnd()))
                .contains("real | value");
    }

    @Test
    void shouldHandleWhitespaceVariations() {
        String sourceCode = """
                class Test {
                    @TableTest   (   \"""
                        a | b
                        1 | 2
                        \"""   )
                    void test1() {}

                    @TableTest(\"""
                a|b
                3|4
                \""")
                    void test2() {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(2);
    }

    @Test
    void shouldHandleValueParameterWithSpaces() {
        String sourceCode = """
                class Test {
                    @TableTest(value = \"""
                        x | y
                        1 | 2
                        \""")
                    void test1() {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(1);
        assertThat(sourceCode.substring(
                        matches.get(0).tableContentStart(), matches.get(0).tableContentEnd()))
                .contains("x | y");
    }

    @Test
    void shouldHandleValueParameterWithoutSpaces() {
        String sourceCode = """
                class Test {
                    @TableTest(value=\"""
                        x | y
                        1 | 2
                        \""")
                    void test1() {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(1);
        assertThat(sourceCode.substring(
                        matches.get(0).tableContentStart(), matches.get(0).tableContentEnd()))
                .contains("x | y");
    }

    @Test
    void shouldHandleEmptySourceFile() {
        String sourceCode = "";

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).isEmpty();
    }

    @Test
    void shouldHandleSourceWithOnlyWhitespace() {
        String sourceCode = "   \n\n   \t\t  \n  ";

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).isEmpty();
    }

    @Test
    void shouldThrowNullPointerExceptionWhenSourceCodeIsNull() {
        assertThatThrownBy(() -> extractor.findAll(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("sourceCode must not be null");
    }

    @Test
    void shouldIgnoreRegularStringsAndOnlyExtractTextBlocks() {
        String sourceCode = """
                class Test {
                    // Regular string with escape sequences - should NOT be extracted
                    @TableTest("a | b\\n1 | 2")
                    void test1() {}

                    // Text block - SHOULD be extracted
                    @TableTest(\"""
                        x | y
                        3 | 4
                        \""")
                    void test2() {}

                    // Another regular string - should NOT be extracted
                    @TableTest(value = "name | age\\nAlice | 30")
                    void test3() {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        // Should only find the text block (test2), not the regular strings (test1, test3)
        assertThat(matches).hasSize(1);
        assertThat(sourceCode.substring(
                        matches.get(0).tableContentStart(), matches.get(0).tableContentEnd()))
                .contains("x | y")
                .contains("3 | 4");
    }

    @Test
    void shouldHandleMultipleParameters() {
        String sourceCode = """
                class Test {
                    @TableTest(resource="data.csv", value=\"""
                        a | b
                        1 | 2
                        \""")
                    void test1() {}

                    @TableTest(value=\"""
                        x | y
                        3 | 4
                        \""", encoding="UTF-8")
                    void test2() {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(2);
        assertThat(sourceCode.substring(
                        matches.get(0).tableContentStart(), matches.get(0).tableContentEnd()))
                .contains("a | b");
        assertThat(sourceCode.substring(
                        matches.get(1).tableContentStart(), matches.get(1).tableContentEnd()))
                .contains("x | y");
    }

    @Test
    void shouldDetectBaseIndentation() {
        String sourceCode = """
                    @TableTest(\"""
                    x | y
                    1 | 2
                    \""")
                    void test() {}
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(1);
        String extractedIndent = sourceCode.substring(
                matches.get(0).baseIndentStart(), matches.get(0).baseIndentEnd());
        assertThat(extractedIndent).isEqualTo("    ");
    }

    @Test
    void shouldDetectIndentationInNestedClass() {
        String sourceCode = """
                class Outer {
                    class Inner {
                        @TableTest(\"""
                            x | y
                            1 | 2
                            \""")
                        void test() {}
                    }
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(1);
        String extractedIndent = sourceCode.substring(
                matches.get(0).baseIndentStart(), matches.get(0).baseIndentEnd());
        assertThat(extractedIndent).isEqualTo("        ");
    }

    @Test
    void shouldHandleCharLiteralsWithSpecialChars() {
        String sourceCode = """
                class Test {
                    char quote = '"';
                    char brace = '{';
                    char slash = '/';

                    @TableTest(\"""
                        x | y
                        1 | 2
                        \""")
                    void test() {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(1);
        assertThat(sourceCode.substring(
                        matches.get(0).tableContentStart(), matches.get(0).tableContentEnd()))
                .contains("x | y");
    }

    @Test
    void shouldHandleInlineComments() {
        String sourceCode = """
                class Test {
                    @TableTest( // inline comment
                    \"""
                        name | age
                        Alice | 30
                        \""")
                    void test1() {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(1);
        String extracted = sourceCode.substring(
                matches.get(0).tableContentStart(), matches.get(0).tableContentEnd());
        assertThat(extracted).contains("name | age");
        assertThat(extracted).contains("Alice | 30");
    }

    @Test
    void shouldHandleBlockCommentsInAnnotation() {
        String sourceCode = """
                class Test {
                    @TableTest(/* comment */ \"""
                        name | age
                        Alice | 30
                        \""")
                    void test1() {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(1);
        String extracted = sourceCode.substring(
                matches.get(0).tableContentStart(), matches.get(0).tableContentEnd());
        assertThat(extracted).contains("name | age");
        assertThat(extracted).contains("Alice | 30");
    }

    @Test
    void shouldHandleMultipleAnnotationsOnSameLine() {
        String sourceCode = """
                class Test {
                    @Test @TableTest(\"""
                        x | y
                        1 | 2
                        \""")
                    void test1() {}

                    @Disabled @Test @TableTest(\"""
                        a | b
                        3 | 4
                        \""")
                    void test2() {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(2);

        // Verify base indentation is extracted correctly (should be just whitespace, not including @Test)
        String indent1 = sourceCode.substring(
                matches.get(0).baseIndentStart(), matches.get(0).baseIndentEnd());
        String indent2 = sourceCode.substring(
                matches.get(1).baseIndentStart(), matches.get(1).baseIndentEnd());

        assertThat(indent1).isEqualTo("    ");
        assertThat(indent2).isEqualTo("    ");
    }

    // ========== Kotlin Support Tests ==========

    @Test
    void shouldExtractFromKotlinFile() {
        String sourceCode = """
                import org.tabletest.TableTest

                class CalculatorTest {
                    @TableTest(\"""
                        a | b | sum
                        1 | 2 | 3
                        5 | 3 | 8
                        \""")
                    fun testAddition(a: Int, b: Int, sum: Int) {
                        assertThat(a + b).isEqualTo(sum)
                    }
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(1);
        String extracted = sourceCode.substring(
                matches.get(0).tableContentStart(), matches.get(0).tableContentEnd());
        String normalized = extracted.stripIndent().strip();
        assertThat(normalized).contains("a | b | sum");
    }

    @Test
    void shouldExtractMultipleTablesFromKotlinFile() {
        String sourceCode = """
                class MyTest {
                    @TableTest(\"""
                        x | result
                        1 | 2
                        \""")
                    fun test1(x: Int, result: Int) {}

                    @TableTest(\"""
                        name | age
                        Alice | 30
                        Bob | 25
                        \""")
                    fun test2(name: String, age: Int) {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(2);
        assertThat(sourceCode.substring(
                        matches.get(0).tableContentStart(), matches.get(0).tableContentEnd()))
                .contains("x | result");
        assertThat(sourceCode.substring(
                        matches.get(1).tableContentStart(), matches.get(1).tableContentEnd()))
                .contains("name | age");
    }

    @Test
    void shouldHandleKotlinProperties() {
        String sourceCode = """
                class Test {
                    val testData = "some data"

                    @TableTest(\"""
                        x | y
                        1 | 2
                        \""")
                    fun testMethod(x: Int, y: Int) {
                        assertThat(x + 1).isEqualTo(y)
                    }
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(1);
        assertThat(sourceCode.substring(
                        matches.get(0).tableContentStart(), matches.get(0).tableContentEnd()))
                .contains("x | y");
    }

    @Test
    void shouldHandleKotlinNestedClasses() {
        String sourceCode = """
                class Outer {
                    inner class Inner {
                        @TableTest(\"""
                            x | y
                            1 | 2
                            \""")
                        fun test() {}
                    }
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(1);
        String extractedIndent = sourceCode.substring(
                matches.get(0).baseIndentStart(), matches.get(0).baseIndentEnd());
        assertThat(extractedIndent).isEqualTo("        ");
    }

    @Test
    void shouldHandleKotlinCompanionObject() {
        String sourceCode = """
                class Test {
                    companion object {
                        @TableTest(\"""
                            x | y
                            1 | 2
                            \""")
                        fun testStatic(x: Int, y: Int) {}
                    }
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(1);
        assertThat(sourceCode.substring(
                        matches.get(0).tableContentStart(), matches.get(0).tableContentEnd()))
                .contains("x | y");
    }

    @Test
    void shouldIgnoreKotlinStringTemplates() {
        String sourceCode = """
                class Test {
                    val example = "@TableTest(\\"\\"\\"\\nx|y\\n1|2\\n\\"\\"\\")"

                    @TableTest(\"""
                        real | data
                        3 | 4
                        \""")
                    fun actualTest(real: Int, data: Int) {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        // Should only find the real annotation, not the one in the string
        assertThat(matches).hasSize(1);
        assertThat(sourceCode.substring(
                        matches.get(0).tableContentStart(), matches.get(0).tableContentEnd()))
                .contains("real | data");
    }

    // ========== Additional Edge Cases and Robustness Tests ==========

    @Test
    void shouldCaptureCorrectPositions() {
        String sourceCode = """
                @TableTest(\"""
                    x | y
                    1 | 2
                    \""")
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(1);
        TableMatch match = matches.get(0);

        // Verify we can extract the table content from source using the positions
        String tableContent = sourceCode.substring(match.tableContentStart(), match.tableContentEnd());
        assertThat(tableContent).contains("x | y");
        assertThat(tableContent).contains("1 | 2");

        // Verify base indent extraction
        String baseIndent = sourceCode.substring(match.baseIndentStart(), match.baseIndentEnd());
        assertThat(baseIndent).isEmpty(); // Top-level annotation has no indent
    }

    @Test
    void shouldHandleInvalidAnnotationSyntax() {
        String sourceCode = """
                class Test {
                    @TableTest(
                        name | age
                        Alice | 30
                    )
                    void test1() {}

                    @TableTest("regular string not text block")
                    void test2() {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        // Invalid syntax (missing text block quotes) - finds nothing
        assertThat(matches).isEmpty();
    }

    @Test
    void shouldHandleMalformedStringLiterals() {
        String sourceCode = """
                class Test {
                    @TableTest(\"""
                        name | age
                        Alice | 30
                    void test1() {}

                    @TableTest(""
                        x | y
                        1 | 2
                        "")
                    void test2() {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        // Malformed literals (unclosed text blocks) - finds nothing
        assertThat(matches).isEmpty();
    }

    @Test
    void shouldHandleNonTableTestAnnotations() {
        String sourceCode = """
                class Test {
                    @Test
                    void test1() {}

                    @ParameterizedTest
                    @CsvSource(\"""
                        name, age
                        Alice, 30
                        \""")
                    void test2(String name, int age) {}

                    @MyCustomAnnotation(\"""
                        a | b
                        1 | 2
                        \""")
                    void test3() {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        // Non-TableTest annotations - finds nothing
        assertThat(matches).isEmpty();
    }

    @Test
    void shouldHandleCorruptedSourceFiles() {
        String sourceCode = """
                class Test {
                    @TableTest(\"""
                        name | age
                        Alice | 30
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        // Incomplete/corrupted source (missing closing braces) - finds nothing
        assertThat(matches).isEmpty();
    }

    @Test
    void shouldHandleEmptyTableContent() {
        String sourceCode = """
                class Test {
                    @TableTest(\"""
                        \""")
                    void test1() {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        // Extraction should succeed (parsing may fail, but that's not the extractor's concern)
        assertThat(matches).hasSize(1);
        String extracted = sourceCode.substring(
                matches.get(0).tableContentStart(), matches.get(0).tableContentEnd());
        assertThat(extracted.stripIndent().strip()).isEmpty();
    }

    @Test
    void shouldPreserveEscapeSequences() {
        String sourceCode = """
                class Test {
                    @TableTest(\"""
                        name | quote
                        Alice | She said "hello"
                        Bob | Line1
                Line2
                        \""")
                    void test1() {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(1);
        String extractedText = sourceCode.substring(
                matches.get(0).tableContentStart(), matches.get(0).tableContentEnd());
        // Text blocks handle escape sequences at compile time, so quotes appear as regular quotes
        assertThat(extractedText).contains("She said \"hello\"");
        // Actual newline appears in the text block (not \n escape sequence)
        assertThat(extractedText).contains("Line1\nLine2");
    }

    @Test
    void shouldMatchFullyQualifiedDeprecatedAnnotation() {
        String sourceCode = """
                class Test {
                    @io.github.nchaugen.tabletest.junit.TableTest(\"""
                        name | age
                        Alice | 30
                        \""")
                    void test1() {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        // Fully qualified annotations are supported - matches on last identifier component
        assertThat(matches).hasSize(1);
        assertThat(sourceCode.substring(
                        matches.get(0).tableContentStart(), matches.get(0).tableContentEnd()))
                .contains("name | age");
    }

    @Test
    void shouldMatchFullyQualifiedAnnotation() {
        String sourceCode = """
                class Test {
                    @org.tabletest.junit.TableTest(\"""
                        name | age
                        Alice | 30
                        \""")
                    void test1() {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        // Fully qualified annotations are supported - matches on last identifier component
        assertThat(matches).hasSize(1);
        assertThat(sourceCode.substring(
                        matches.get(0).tableContentStart(), matches.get(0).tableContentEnd()))
                .contains("name | age");
    }

    @Test
    void shouldMatchAnyTableTestAnnotationRegardlessOfPackage() {
        String sourceCode = """
                class Test {
                    // Known limitation: matches on simple name "TableTest", not full package
                    @com.example.different.TableTest(\"""
                        x | y
                        1 | 2
                        \""")
                    void test1() {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        // Acceptable limitation: any annotation ending with .TableTest will be extracted
        // This is unlikely to cause issues in practice since @TableTest is relatively unique
        assertThat(matches).hasSize(1);
        assertThat(sourceCode.substring(
                        matches.get(0).tableContentStart(), matches.get(0).tableContentEnd()))
                .contains("x | y");
    }

    @Test
    void shouldHandleMixedLineEndings() {
        // Test with Windows-style CRLF line endings
        String sourceCodeCrlf = """
            class Test {\r
                @TableTest(""\"\r
                    name | age\r
                    Alice | 30\r
                    ""\")\r
                void test1() {}\r
            }\r
            """;

        List<TableMatch> matchesCrlf = extractor.findAll(sourceCodeCrlf);

        assertThat(matchesCrlf).hasSize(1);
        assertThat(sourceCodeCrlf.substring(
                        matchesCrlf.get(0).tableContentStart(),
                        matchesCrlf.get(0).tableContentEnd()))
                .contains("name | age");

        // Test with Unix-style LF line endings
        String sourceCodeLf = """
            class Test {
                @TableTest(""\"
                    name | age
                    Alice | 30
                    ""\")
                void test1() {}
            }
            """;

        List<TableMatch> matchesLf = extractor.findAll(sourceCodeLf);

        assertThat(matchesLf).hasSize(1);
        assertThat(sourceCodeLf.substring(
                        matchesLf.get(0).tableContentStart(), matchesLf.get(0).tableContentEnd()))
                .contains("name | age");
    }

    @Test
    void shouldDetectIndentationWithOpeningQuotesOnSeparateLine() {
        String sourceCode = """
                    @TableTest(
                    \"""
                    x | y
                    1 | 2
                    \""")
                    void test() {}
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(1);
        String extractedIndent = sourceCode.substring(
                matches.get(0).baseIndentStart(), matches.get(0).baseIndentEnd());
        assertThat(extractedIndent).isEqualTo("    ");
    }

    @Test
    void shouldIgnoreWhitespaceAroundAnnotationWhenDetectingIndent() {
        String sourceCode = """
                    @TableTest   (   \"""
                        x | y
                        1 | 2
                        \"""   )
                    void test() {}
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(1);
        String extractedIndent = sourceCode.substring(
                matches.get(0).baseIndentStart(), matches.get(0).baseIndentEnd());
        assertThat(extractedIndent).isEqualTo("    ");
    }

    @DisplayName("Takes the base indent from the annotation line")
    @Description("""
            The base indent is the indentation of the code surrounding the table. The Indentation
            feature re-indents the formatted table relative to it.

            Two indented rows, and not one. One row alone would also pass against an indent fixed
            in the code.
            """)
    @TableTest("""
        Scenario                 | Source lines                                               | Base indent?
        Top-level annotation     | ['@TableTest(\"""', 'x|y', '1|2', '\""")']                 | ''
        Two-space indented code  | ['  @TableTest(\"""', '  x|y', '  1|2', '  \""")']         | '  '
        Four-space indented code | ['    @TableTest(\"""', '    x|y', '    1|2', '    \""")'] | '    '
        """)
    void detectsBaseIndent(@Lines List<String> sourceLines, String indent) {
        assertThat(baseIndentOf(sourceLines)).isEqualTo(indent);
    }

    @DisplayName("Preserves the tabs and spaces of the base indent")
    @Description("""
            The formatter reproduces the base indent verbatim and never normalises it. Code indented
            with tabs, or with a mix of tabs and spaces, keeps that exact whitespace.
            """)
    @TableTest("""
        Scenario                 | Source lines                                               | Base indent?
        Single-tab indented code | ['\t@TableTest(\"""', '\tx|y', '\t1|2', '\t\""")']         | '\t'
        Two-tab indented code    | ['\t\t@TableTest(\"""', '\t\tx|y', '\t\t1|2', '\t\t\""")'] | '\t\t'
        Tab then two spaces      | ['\t  @TableTest(\"""', '\t  x|y', '\t  1|2', '\t  \""")'] | '\t  '
        Two spaces then tab      | ['  \t@TableTest(\"""', '  \tx|y', '  \t1|2', '  \t\""")'] | '  \t'
        """)
    void preservesTabsAndSpacesInBaseIndent(@Lines List<String> sourceLines, String indent) {
        assertThat(baseIndentOf(sourceLines)).isEqualTo(indent);
    }

    @DisplayName("Takes the base indent from quotes on a line of their own")
    @Description("""
            The opening quotes of a text block stand on a line of their own when only whitespace
            comes before them on that line. The base indent is then the whitespace before the
            quotes, and the Indentation feature adds no level to it.

            Anything else before the quotes on their line keeps the annotation line as the start
            of the indent. A string array always starts from the annotation line.
            """)
    @TableTest("""
        Scenario                                   | Source lines                                                                          | Indent starts from? | Base indent?
        Quotes right after the parenthesis         | ['  @TableTest(\"""', '      x|y', '      1|2', '      \""")']                        | ANNOTATION_LINE     | '  '
        Quotes alone on the next line              | ['  @TableTest(', '      \"""', '      x|y', '      1|2', '      \""")']              | OPENING_QUOTES_LINE | '      '
        A comment after the parenthesis            | ['  @TableTest( // prices', '      \"""', '      x|y', '      1|2', '      \""")']    | OPENING_QUOTES_LINE | '      '
        A comment before the quotes                | ['  @TableTest(', '      /* prices */ \"""', '      x|y', '      1|2', '      \""")'] | ANNOTATION_LINE     | '  '
        A member name before the quotes            | ['  @TableTest(', '      value = \"""', '      x|y', '      1|2', '      \""")']      | ANNOTATION_LINE     | '  '
        String array, brace alone on the next line | ['  @TableTest(', '      {', '      "x|y",', '      "1|2"', '      })']               | ANNOTATION_LINE     | '  '
        """)
    void takesTheBaseIndentFromQuotesOnTheirOwnLine(
            @Lines List<String> sourceLines, TableMatch.IndentOrigin indentStartsFrom, String baseIndent) {
        assertThat(onlyTableIn(sourceLines).indentOrigin()).isEqualTo(indentStartsFrom);
        assertThat(baseIndentOf(sourceLines)).isEqualTo(baseIndent);
    }

    /** The base indent the extractor reads from the one table in these lines of source. */
    private String baseIndentOf(List<String> sourceLines) {
        TableMatch match = onlyTableIn(sourceLines);
        return sourceOf(sourceLines).substring(match.baseIndentStart(), match.baseIndentEnd());
    }

    /** The one table the extractor finds in these lines of source. */
    private TableMatch onlyTableIn(List<String> sourceLines) {
        List<TableMatch> matches = extractor.findAll(sourceOf(sourceLines));

        assertThat(matches).hasSize(1);
        return matches.get(0);
    }

    private static String sourceOf(List<String> sourceLines) {
        return String.join("\n", sourceLines) + "\n";
    }

    // ========== String Array Tests ==========

    @Test
    void shouldExtractStringArray() {
        String sourceCode = """
                class Test {
                    @TableTest({"a|b", "1|2"})
                    void test() {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(1);
        TableMatch match = matches.get(0);
        assertThat(match.matchType()).isEqualTo(TableMatch.MatchType.STRING_ARRAY);
        String content = sourceCode.substring(match.tableContentStart(), match.tableContentEnd());
        assertThat(content).isEqualTo("\"a|b\", \"1|2\"");
    }

    @Test
    void shouldExtractStringArrayWithValueParameter() {
        String sourceCode = """
                class Test {
                    @TableTest(value = {"a|b", "1|2"})
                    void test() {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(1);
        assertThat(matches.get(0).matchType()).isEqualTo(TableMatch.MatchType.STRING_ARRAY);
        String content = sourceCode.substring(
                matches.get(0).tableContentStart(), matches.get(0).tableContentEnd());
        assertThat(content).isEqualTo("\"a|b\", \"1|2\"");
    }

    @Test
    void shouldExtractStringArrayWithWhitespaceVariations() {
        String sourceCode = """
                class Test {
                    @TableTest({  "a|b" ,  "1|2"  })
                    void test() {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(1);
        assertThat(matches.get(0).matchType()).isEqualTo(TableMatch.MatchType.STRING_ARRAY);
    }

    @Test
    void shouldExtractStringArrayWithTrailingComma() {
        String sourceCode = """
                class Test {
                    @TableTest({"a|b", "1|2",})
                    void test() {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(1);
        assertThat(matches.get(0).matchType()).isEqualTo(TableMatch.MatchType.STRING_ARRAY);
    }

    @Test
    void shouldExtractStringArrayWithEntriesOnSeparateLines() {
        String sourceCode = """
                class Test {
                    @TableTest({
                        "a|b",
                        "1|2"
                    })
                    void test() {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(1);
        assertThat(matches.get(0).matchType()).isEqualTo(TableMatch.MatchType.STRING_ARRAY);
    }

    @Test
    void shouldExtractMixOfTextBlockAndStringArray() {
        String sourceCode = """
                class Test {
                    @TableTest(\"""
                        a | b
                        1 | 2
                        \""")
                    void test1() {}

                    @TableTest({"x|y", "3|4"})
                    void test2() {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(2);
        assertThat(matches.get(0).matchType()).isEqualTo(TableMatch.MatchType.TEXT_BLOCK);
        assertThat(matches.get(1).matchType()).isEqualTo(TableMatch.MatchType.STRING_ARRAY);
    }

    @Test
    void shouldIgnoreStringArrayInComments() {
        String sourceCode = """
                class Test {
                    // @TableTest({"a|b", "1|2"})
                    /* @TableTest({"x|y", "3|4"}) */

                    @TableTest({"real|data", "5|6"})
                    void test() {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(1);
        String content = sourceCode.substring(
                matches.get(0).tableContentStart(), matches.get(0).tableContentEnd());
        assertThat(content).contains("real|data");
    }

    @Test
    void shouldExtractStringArrayWithCommentsInsideArray() {
        String sourceCode = """
                class Test {
                    @TableTest({
                        "a|b", // header
                        "1|2"
                    })
                    void test() {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(1);
        assertThat(matches.get(0).matchType()).isEqualTo(TableMatch.MatchType.STRING_ARRAY);
    }

    @Test
    void shouldDetectBaseIndentationForStringArray() {
        String sourceCode = """
                class Test {
                    @TableTest({"a|b", "1|2"})
                    void test() {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        assertThat(matches).hasSize(1);
        String indent = sourceCode.substring(
                matches.get(0).baseIndentStart(), matches.get(0).baseIndentEnd());
        assertThat(indent).isEqualTo("    ");
    }

    // ========== Escaped Quotes Tests ==========

    @Test
    void shouldIgnoreTableTestWithEscapedQuotesInTextBlock() {
        // Regression test for dogfooding bug: @TableTest(\""" ... \""") inside a text block
        // should be treated as content, not as a real annotation
        String sourceCode = """
                class Test {
                    void testMethod() {
                        var fixture = \"""
                            class Example {
                                @TableTest(\\\"""
                                    name | age
                                    Alice | 30
                                    \\\""")
                                void exampleTest() {}
                            }
                            \""";
                    }
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        // Should NOT find any matches - the @TableTest is inside a text block (fixture)
        assertThat(matches).isEmpty();
    }

    @Test
    void shouldIgnoreEmptyTableTestWithEscapedQuotesInTextBlock() {
        // Specific case from TableTestExtractorTest.shouldHandleEmptyTableContent
        String sourceCode = """
                class Test {
                    void testMethod() {
                        var fixture = \"""
                            class Example {
                                @TableTest(\\\"""
                                    \\\""")
                                void exampleTest() {}
                            }
                            \""";
                    }
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        // Should NOT find any matches - the @TableTest is inside a text block (fixture)
        assertThat(matches).isEmpty();
    }

    @Test
    void shouldDistinguishBetweenEscapedAndRealTableTest() {
        // Test with both: @TableTest inside text block (escaped) AND real @TableTest
        String sourceCode = """
                class Test {
                    void testMethod() {
                        var fixture = \"""
                            @TableTest(\\\"""
                                fake | data
                                1 | 2
                                \\\""")
                            \""";
                    }

                    @TableTest(\"""
                        real | data
                        3 | 4
                        \""")
                    void actualTest(int real, int data) {}
                }
                """;

        List<TableMatch> matches = extractor.findAll(sourceCode);

        // Should find exactly 1 match (the real annotation, not the one in the text block)
        assertThat(matches).hasSize(1);
        String extracted = sourceCode.substring(
                matches.get(0).tableContentStart(), matches.get(0).tableContentEnd());
        String normalized = extracted.stripIndent().strip();
        assertThat(normalized).contains("real | data");
        assertThat(normalized).doesNotContain("fake | data");
    }
}
