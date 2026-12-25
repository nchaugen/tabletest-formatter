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

/**
 * Immutable value object representing a matched @TableTest annotation in source code.
 *
 * @param matchType         the type of table content (text block or string array)
 * @param tableContentStart byte offset where table content starts
 * @param tableContentEnd   byte offset where table content ends
 * @param baseIndentStart   byte offset where base indentation starts
 * @param baseIndentEnd     byte offset where base indentation ends
 * @param indentOrigin      the line that the base indentation comes from
 */
public record TableMatch(
        MatchType matchType,
        int tableContentStart,
        int tableContentEnd,
        int baseIndentStart,
        int baseIndentEnd,
        IndentOrigin indentOrigin) {

    enum MatchType {
        TEXT_BLOCK,
        STRING_ARRAY
    }

    /** The line that the indent of a table starts from. */
    enum IndentOrigin {
        /** The line of the annotation: the table lines get its indentation plus one configured level. */
        ANNOTATION_LINE,
        /** The opening quotes of a text block on a line of their own: the table lines get its exact indentation. */
        OPENING_QUOTES_LINE
    }
}
