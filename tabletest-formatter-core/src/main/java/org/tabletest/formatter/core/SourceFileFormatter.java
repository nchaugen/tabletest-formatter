/*
 * Copyright 2025-present Nils Christian Haugen
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.tabletest.formatter.core;

import org.tabletest.formatter.config.Config;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Formats source files containing @TableTest annotations.
 * Processes matches in reverse order to avoid offset tracking.
 * A table that is not valid stays unchanged, and a formatted table keeps the line endings of the file.
 * The rows of a text block follow its opening quotes when the quotes stand on a line of their own.
 */
public class SourceFileFormatter {

    private final TableTestFormatter formatter;
    private final TableTestExtractor extractor;
    private final StringArrayContentParser arrayContentParser;

    public SourceFileFormatter() {
        this.formatter = new TableTestFormatter();
        this.extractor = new TableTestExtractor();
        this.arrayContentParser = new StringArrayContentParser();
    }

    /**
     * Formats all TableTest tables found in a source file using the provided configuration.
     *
     * @param content the source file content
     * @param config  the formatting configuration
     * @return the formatted content, or original if no changes needed
     */
    public String format(String content, Config config) {
        List<TableMatch> matches = extractor.findAll(content);

        return matches.isEmpty() ? content : formatMatches(content, matches, config);
    }

    private String formatMatches(String content, List<TableMatch> matches, Config config) {
        return matches.stream()
                .sorted(Comparator.comparingInt(TableMatch::tableContentStart).reversed())
                .reduce(content, (result, match) -> formatMatch(result, content, match, config), (s1, s2) -> s1);
    }

    private String formatMatch(String result, String originalContent, TableMatch match, Config config) {
        String original = originalContent.substring(match.tableContentStart(), match.tableContentEnd());
        String baseIndentString = originalContent.substring(match.baseIndentStart(), match.baseIndentEnd());
        String withLineFeeds = original.replace("\r\n", "\n");

        Optional<String> formatted = switch (match.matchType()) {
            case TEXT_BLOCK -> formatTextBlock(withLineFeeds, baseIndentString, match.indentOrigin(), config);
            case STRING_ARRAY -> formatStringArray(withLineFeeds, baseIndentString, config);
        };

        return formatted
                .filter(text -> !text.equals(withLineFeeds))
                .map(text -> text.replace("\n", lineEndingOf(originalContent)))
                .map(text -> result.substring(0, match.tableContentStart())
                        + text
                        + result.substring(match.tableContentEnd()))
                .orElse(result);
    }

    /** The first line ending decides, as a file normally has one kind. */
    private static String lineEndingOf(String content) {
        int firstLineFeed = content.indexOf('\n');
        return firstLineFeed > 0 && content.charAt(firstLineFeed - 1) == '\r' ? "\r\n" : "\n";
    }

    private Optional<String> formatTextBlock(
            String table, String baseIndentString, TableMatch.IndentOrigin indentOrigin, Config config) {
        // Ensure at least one newline after the opening quotes ("""): required syntax in Java,
        // better readability in Kotlin. Indented formatting normalises to exactly one newline;
        // without indentation, existing leading newlines pass through unchanged.
        return formatAtIndentOf(table, baseIndentString, indentOrigin, config)
                .filter(formatted -> !formatted.equals(table))
                .map(formatted -> formatted.startsWith("\n") ? formatted : "\n" + formatted);
    }

    /**
     * A table follows opening quotes on a line of their own: it gets the exact indentation of that line.
     * Any other table gets the indentation of the annotation line plus one configured level.
     * With an indent size of zero, no table is indented.
     */
    private Optional<String> formatAtIndentOf(
            String table, String baseIndentString, TableMatch.IndentOrigin indentOrigin, Config config) {
        boolean followsOpeningQuotes =
                indentOrigin == TableMatch.IndentOrigin.OPENING_QUOTES_LINE && config.indentSize() > 0;

        return followsOpeningQuotes
                ? formatter.formatAtIndent(table, baseIndentString)
                : formatter.formatIfValid(table, baseIndentString, config);
    }

    private Optional<String> formatStringArray(String arrayContent, String baseIndentString, Config config) {
        List<StringArrayItem> items = arrayContentParser.parse(arrayContent);
        List<String> entryValues = items.stream()
                .filter(StringArrayItem.Entry.class::isInstance)
                .map(item -> ((StringArrayItem.Entry) item).value())
                .toList();

        String indent = config.indentSize() > 0
                ? baseIndentString + config.indentStyle().repeat(config.indentSize())
                : baseIndentString;

        // Without one formatted line for each entry, the lines cannot go back into the array
        return formatter
                .formatIfValid(String.join("\n", entryValues), "", Config.NO_INDENT)
                .map(this::splitIntoEntryLines)
                .filter(entryLines -> entryLines.size() == entryValues.size())
                .map(entryLines -> "\n" + renderArrayLines(items, entryLines, indent) + "\n" + baseIndentString);
    }

    private List<String> splitIntoEntryLines(String formattedTable) {
        List<String> lines = new ArrayList<>(Arrays.asList(formattedTable.split("\n", -1)));
        // Remove trailing empty element from split (artifact of the trailing newline)
        if (!lines.isEmpty() && lines.get(lines.size() - 1).isEmpty()) {
            lines.remove(lines.size() - 1);
        }
        return lines;
    }

    /**
     * Rebuilds the array lines in source order: each entry padded for aligned closing
     * quotes, comments kept in place — on their own line, or appended to the preceding
     * line when they did not start their source line.
     */
    private String renderArrayLines(List<StringArrayItem> items, List<String> formattedEntries, String indent) {
        int maxWidth =
                formattedEntries.stream().mapToInt(DisplayWidth::of).max().orElse(0);

        List<String> lines = new ArrayList<>();
        int entryIndex = 0;
        for (StringArrayItem item : items) {
            if (item instanceof StringArrayItem.Entry) {
                String cell = "\"" + padRight(formattedEntries.get(entryIndex), maxWidth) + "\"";
                entryIndex++;
                lines.add(indent + cell + (entryIndex < formattedEntries.size() ? "," : ""));
            } else if (item instanceof StringArrayItem.Comment comment) {
                if (comment.startsLine() || lines.isEmpty()) {
                    lines.add(indent + comment.text());
                } else {
                    lines.set(lines.size() - 1, lines.get(lines.size() - 1) + " " + comment.text());
                }
            }
        }
        return String.join("\n", lines);
    }

    private String padRight(String value, int width) {
        int padding = width - DisplayWidth.of(value);
        return padding > 0 ? value + " ".repeat(padding) : value;
    }
}
