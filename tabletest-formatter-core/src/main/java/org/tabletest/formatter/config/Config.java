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

import java.util.Objects;

/**
 * File formatting configuration: the characters of one indent level. An indent of tabs can end with spaces,
 * where the level is not a whole number of tabs wide.
 */
public record Config(IndentStyle indentStyle, int indentSize, int extraSpaces) {

    /**
     * Default indentation for tables in Java and Kotlin files
     */
    public static final Config SPACES_4 = new Config(IndentStyle.SPACE, 4);

    /**
     * No indentation for tables in .table files
     */
    public static final Config NO_INDENT = new Config(IndentStyle.SPACE, 0);

    /**
     * Creates a configuration with validation.
     *
     * @param indentStyle the type of indentation (must not be null)
     * @param indentSize the number of indent characters (must be >= 0)
     * @param extraSpaces the number of spaces after the indent characters (must be >= 0)
     * @throws NullPointerException     if indentStyle is null
     * @throws IllegalArgumentException if indentSize or extraSpaces is negative
     */
    public Config {
        Objects.requireNonNull(indentStyle, "indentStyle must not be null");
        if (indentSize < 0) {
            throw new IllegalArgumentException("indentSize must not be negative: " + indentSize);
        }
        if (extraSpaces < 0) {
            throw new IllegalArgumentException("extraSpaces must not be negative: " + extraSpaces);
        }
    }

    /**
     * Creates a configuration with one kind of indent character.
     *
     * @param indentStyle the type of indentation (must not be null)
     * @param indentSize the number of indent characters (must be >= 0)
     */
    public Config(IndentStyle indentStyle, int indentSize) {
        this(indentStyle, indentSize, 0);
    }

    /**
     * The text that indents a line by one level.
     */
    public String indent() {
        return indentStyle.repeat(indentSize) + IndentStyle.SPACE.repeat(extraSpaces);
    }
}
