package org.tabletest.formatter.core;

import org.junit.jupiter.api.DisplayName;
import org.tabletest.formatter.config.Config;
import org.tabletest.formatter.config.IndentStyle;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.junit.TypeConverter;
import org.tabletest.reporter.junit.Lines;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Indentation")
public class IndentationTest {

    private final TableTestFormatter formatter = new TableTestFormatter();
    private final SourceFileFormatter sourceFormatter = new SourceFileFormatter();

    @DisplayName("Re-indents every table line from scratch")
    @Description("""
            The formatter strips the leading whitespace from each input line. It then re-indents the
            line with the base indent plus one level of the configured indent. The base indent is
            the indentation of the surrounding code. A blank line stays completely empty.

            The final element of Result lines is the indent of the closing text block quotes. It
            is empty when the indent size is zero. The next rule shows that line with the quotes
            on it.

            The style is spaces or tabs. With a tab style, each level is that many tab characters,
            and the formatter keeps them as tabs.
            """)
    @TableTest("""
        Scenario                       | Table lines                                | Base indent | Configured indent | Result lines?
        No indent configured           | ["name|age", "Alice|30"]                   | ''          | space:0           | ["name  | age", "Alice | 30", ""]
        Spaces, no base indent         | ["name|age", "Alice|30"]                   | ''          | space:4           | ["    name  | age", "    Alice | 30", "    "]
        Spaces on top of a base indent | ["name|age", "Alice|30"]                   | '    '      | space:2           | ["      name  | age", "      Alice | 30", "      "]
        Tabs, one per level            | ["name|age", "Alice|30"]                   | ''          | tab:1             | ["\tname  | age", "\tAlice | 30", "\t"]
        Tabs, two per level            | ["name|age", "Alice|30"]                   | ''          | tab:2             | ["\t\tname  | age", "\t\tAlice | 30", "\t\t"]
        Input lines indented unevenly  | ["  name|age", "      Alice|30", "Bob|25"] | ''          | space:4           | ["    name  | age", "    Alice | 30", "    Bob   | 25", "    "]
        A header and no data rows      | ["name|age"]                               | ''          | space:4           | ["    name | age", "    "]
        A comment line among the rows  | ["name|age", "// note", "Alice|30"]        | ''          | space:2           | ["  name  | age", "  // note", "  Alice | 30", "  "]
        A blank line among the rows    | ["name|age", "Alice|30", "", "Bob|25"]     | ''          | space:2           | ["  name  | age", "  Alice | 30", "", "  Bob   | 25", "  "]
        """)
    void appliesIndentation(
            @Lines List<String> tableLines, String baseIndent, Config indent, @Lines List<String> resultLines) {
        String result = formatter.format(String.join("\n", tableLines) + "\n", baseIndent, indent);

        assertThat(result).isEqualTo(String.join("\n", resultLines));
    }

    @DisplayName("Starts the indent from the annotation's own line")
    @Description("""
            A table written in a source text sits inside an annotation. The formatter indents
            every line of the block, which means the table lines and the closing quotes. It indents
            them to the indentation of the annotation's own line, plus one configured level.

            The formatter reproduces the indentation of the annotation exactly, whatever mix of
            tabs and spaces it holds. It then adds the configured level in the configured style.

            Source lines hold the block as the author wrote it. Formatted lines hold what the
            formatter writes back. The rule above says what one level of indent is. This rule says
            where the level starts from.

            In every row the opening quotes stand on the line of the annotation. The next rule
            covers opening quotes on a line of their own.
            """)
    @TableTest("""
        Scenario                      | Source lines                                                         | Configured indent | Formatted lines?
        Annotation at the left margin | ['@TableTest(\"""', 'name|age', 'Alice|30', '\""")']                 | space:4           | ['@TableTest(\"""', '    name  | age', '    Alice | 30', '    \""")']
        Annotation indented one level | ['    @TableTest(\"""', '    name|age', '    Alice|30', '    \""")'] | space:4           | ['    @TableTest(\"""', '        name  | age', '        Alice | 30', '        \""")']
        Tab indentation kept as a tab | ['\t@TableTest(\"""', '\tname|age', '\tAlice|30', '\t\""")']         | space:1           | ['\t@TableTest(\"""', '\t name  | age', '\t Alice | 30', '\t \""")']
        Tab style added after a space | ['    @TableTest(\"""', '    name|age', '    Alice|30', '    \""")'] | tab:1             | ['    @TableTest(\"""', '    \tname  | age', '    \tAlice | 30', '    \t\""")']
        Indent size zero stays flush  | ['@TableTest(\"""', 'name|age', 'Alice|30', '\""")']                 | space:0           | ['@TableTest(\"""', 'name  | age', 'Alice | 30', '\""")']
        """)
    void startsTheIndentFromTheAnnotationLine(
            @Lines List<String> sourceLines, Config configuredIndent, @Lines List<String> formattedLines) {
        assertThat(formatted(sourceLines, configuredIndent)).isEqualTo(formattedLines);
    }

    @DisplayName("Follows the opening quotes on a line of their own")
    @Description("""
            Some code formatters write the opening quotes of a text block on the line after the
            annotation. google-java-format and ktfmt do so. The opening quotes then stand on a line
            of their own: only whitespace comes before them on that line.

            The formatter writes the table lines and the closing quotes with the exact whitespace
            of that line. The configured indent does not apply to such a table. So the code
            formatter and this formatter write the same layout. Run this formatter after the code
            formatter.

            With an indent size of zero, this rule does not apply: the formatter indents no table
            in a source file. The last row shows what the formatter writes then.
            """)
    @TableTest("""
        Scenario                                  | Source lines                                                                             | Configured indent    | Formatted lines?
        google-java-format 2.0.0, AOSP style      | ['@TableTest(', '        \"""', '        name|age', '        Alice|30', '        \""")'] | space:4              | ['@TableTest(', '        \"""', '        name  | age', '        Alice | 30', '        \""")']
        google-java-format 2.0.0, Google style    | ['@TableTest(', '    \"""', '    name|age', '    Alice|30', '    \""")']                 | space:2              | ['@TableTest(', '    \"""', '    name  | age', '    Alice | 30', '    \""")']
        Tabs before the quotes                    | ['@TableTest(', '\t\t\"""', '    name|age', '    Alice|30', '    \""")']                 | {'space:4', 'tab:1'} | ['@TableTest(', '\t\t\"""', '\t\tname  | age', '\t\tAlice | 30', '\t\t\""")']
        Rows left of the quotes                   | ['@TableTest(', '        \"""', '    name|age', '    Alice|30', '    \""")']             | space:4              | ['@TableTest(', '        \"""', '        name  | age', '        Alice | 30', '        \""")']
        Kotlin, a comma after the closing quotes  | ['@TableTest(', '  \"""', 'name|age', 'Alice|30', '\""",', ')']                          | space:4              | ['@TableTest(', '  \"""', '  name  | age', '  Alice | 30', '  \""",', ')']
        Kotlin, the header right after the quotes | ['@TableTest(', '  \"""name|age', 'Alice|30', '\""")']                                   | space:4              | ['@TableTest(', '  \"""', '  name  | age', '  Alice | 30', '  \""")']
        Indent size zero                          | ['@TableTest(', '    \"""', '    name|age', '    Alice|30', '    \""")']                 | space:0              | ['@TableTest(', '    \"""', 'name  | age', 'Alice | 30', '    \""")']
        """)
    void followsTheOpeningQuotesOnALineOfTheirOwn(
            @Lines List<String> sourceLines, Config configuredIndent, @Lines List<String> formattedLines) {
        assertThat(formatted(sourceLines, configuredIndent)).isEqualTo(formattedLines);
    }

    /** The lines the source formatter produces for these lines of source at the configured indent. */
    private List<String> formatted(List<String> sourceLines, Config configuredIndent) {
        String result = sourceFormatter.format(String.join("\n", sourceLines) + "\n", configuredIndent);
        return List.of(result.stripTrailing().split("\n", -1));
    }

    @TypeConverter
    public static Config parseIndent(String value) {
        String[] parts = value.split(":");
        return new Config(IndentStyle.valueOf(parts[0].toUpperCase()), Integer.parseInt(parts[1]));
    }
}
