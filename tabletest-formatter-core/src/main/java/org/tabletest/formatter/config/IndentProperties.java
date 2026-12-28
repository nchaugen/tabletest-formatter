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
package org.tabletest.formatter.config;

import java.util.Optional;
import java.util.OptionalInt;

/**
 * The indentation properties that EditorConfig files set for one source file. It knows that EditorConfig
 * counts {@code indent_size} and {@code tab_width} in columns, and turns them into characters.
 *
 * <p>A property that no file sets, or that has a value EditorConfig does not know, is empty.
 *
 * @param style     the value of {@code indent_style}
 * @param size      the value of {@code indent_size} where it is a number
 * @param sizeIsTab whether {@code indent_size} is {@code tab}: one level is as wide as a tab
 * @param tabWidth  the value of {@code tab_width}, which is the size where no file sets it
 */
record IndentProperties(Optional<IndentStyle> style, OptionalInt size, boolean sizeIsTab, OptionalInt tabWidth) {

    static IndentProperties parse(Optional<String> style, Optional<String> size, Optional<String> tabWidth) {
        return new IndentProperties(
                style.flatMap(IndentProperties::parseStyle),
                numberOfAtLeast(0, size),
                size.filter("tab"::equalsIgnoreCase).isPresent(),
                numberOfAtLeast(1, tabWidth));
    }

    Config configOr(Config defaults) {
        if (style.isEmpty() && size.isEmpty() && !sizeIsTab) return defaults;
        return style.orElse(defaults.indentStyle()) == IndentStyle.TAB ? tabsOr(defaults) : spacesOr(defaults);
    }

    private Config spacesOr(Config defaults) {
        OptionalInt columns = sizeIsTab ? tabWidth : size;
        return new Config(IndentStyle.SPACE, columns.orElse(defaults.indentSize()));
    }

    /**
     * One tab where the files give no number of columns, or no indent where the caller wants none. The
     * EditorConfig library reports a missing size as {@code tab}, so the two cannot differ.
     */
    private Config tabsOr(Config defaults) {
        return size.isPresent()
                ? filledWithTabs(size.getAsInt())
                : new Config(IndentStyle.TAB, Math.min(defaults.indentSize(), 1));
    }

    private Config filledWithTabs(int columns) {
        int columnsOfTab = tabWidth.orElse(Math.max(columns, 1));
        int tabs = columns / columnsOfTab;
        int spaces = columns % columnsOfTab;
        return tabs == 0 && spaces > 0
                ? new Config(IndentStyle.SPACE, spaces)
                : new Config(IndentStyle.TAB, tabs, spaces);
    }

    private static Optional<IndentStyle> parseStyle(String value) {
        return switch (value.toLowerCase()) {
            case "tab" -> Optional.of(IndentStyle.TAB);
            case "space" -> Optional.of(IndentStyle.SPACE);
            default -> Optional.empty();
        };
    }

    private static OptionalInt numberOfAtLeast(int minimum, Optional<String> value) {
        try {
            return value.stream()
                    .mapToInt(Integer::parseInt)
                    .filter(number -> number >= minimum)
                    .findFirst();
        } catch (NumberFormatException e) {
            return OptionalInt.empty();
        }
    }
}
