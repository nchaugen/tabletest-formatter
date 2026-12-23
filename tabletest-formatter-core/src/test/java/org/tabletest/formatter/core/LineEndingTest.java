package org.tabletest.formatter.core;

import org.junit.jupiter.api.DisplayName;
import org.tabletest.formatter.config.Config;
import org.tabletest.junit.Description;
import org.tabletest.junit.TableTest;
import org.tabletest.junit.TypeConverterSources;
import org.tabletest.reporter.junit.Lines;

import java.util.List;

import static java.util.stream.Collectors.joining;
import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Line endings")
@TypeConverterSources(StringArrayLayoutTest.class)
class LineEndingTest {

    private final TableTestFormatter formatter = new TableTestFormatter();

    @DisplayName("Keeps the line ending of each line")
    @Description("""
            A file with CRLF line endings keeps them, line by line, so formatting changes only
            whitespace inside the rows. A table cell cannot hold a carriage return, so the rows
            below write it as \\r.
            """)
    @TableTest("""
        Scenario                  | Table lines                            | Formatted lines?
        LF endings                | ["a|b", "x|y", ""]                     | ["a | b", "x | y", ""]
        CRLF endings              | ["a|b\\r", "x|y\\r", ""]               | ["a | b\\r", "x | y\\r", ""]
        CRLF after a comment line | ["a|b\\r", "// note\\r", "x|y\\r", ""] | ["a | b\\r", "// note\\r", "x | y\\r", ""]
        Endings that differ       | ["a|b\\r", "x|y", "z|w\\r"]            | ["a | b\\r", "x | y", "z | w\\r"]
        """)
    void keepsTheLineEndingOfEachLine(@Lines List<String> tableLines, @Lines List<String> formattedLines) {
        assertThat(formatter.format(text(tableLines), "", Config.NO_INDENT)).isEqualTo(text(formattedLines));
    }

    @DisplayName("Keeps the line endings of a source file")
    @Description("""
            A source file on Windows often has CRLF line endings. The formatter lays out a table the
            same way for both line endings, and ends each line that it writes as the file does.
            """)
    @TableTest("""
        Scenario                  | Source lines                                          | Line ending | Configured indent | Formatted lines?
        Text block                | ['@TableTest(\"""', 'a|b', '10|2', '\""")']           | {LF, CRLF}  | space:4           | ['@TableTest(\"""', '    a  | b', '    10 | 2', '    \""")']
        Text block with no indent | ['@TableTest(\"""', 'a|b', '10|2', '\""")']           | {LF, CRLF}  | space:0           | ['@TableTest(\"""', 'a  | b', '10 | 2', '\""")']
        String array              | ['@TableTest({', '"a|b",', '// note', '"10|2"', '})'] | {LF, CRLF}  | space:4           | ['@TableTest({', '    "a  | b",', '    // note', '    "10 | 2"', '})']
        Table that does not parse | ['@TableTest(\"""', 'a|b', '[x|2', '\""")']           | {LF, CRLF}  | space:4           | ['@TableTest(\"""', 'a|b', '[x|2', '\""")']
        """)
    void keepsTheLineEndingsOfASourceFile(
            @Lines List<String> sourceLines,
            LineEnding lineEnding,
            Config configuredIndent,
            @Lines List<String> formattedLines) {
        assertThat(new SourceFileFormatter().format(lineEnding.join(sourceLines), configuredIndent))
                .isEqualTo(lineEnding.join(formattedLines));
    }

    enum LineEnding {
        LF("\n"),
        CRLF("\r\n");

        private final String characters;

        LineEnding(String characters) {
            this.characters = characters;
        }

        String join(List<String> lines) {
            return String.join(characters, lines) + characters;
        }
    }

    /** The lines joined with line feeds, with each written {@code \r} turned into a carriage return. */
    private static String text(List<String> lines) {
        return lines.stream().map(line -> line.replace("\\r", "\r")).collect(joining("\n"));
    }
}
