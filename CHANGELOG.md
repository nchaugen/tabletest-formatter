# TableTest Formatter Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]
### Changed
- **Breaking:** `indent_size` in `.editorconfig` is now a number of columns, as EditorConfig says, and `tab_width` is read. With `indent_style = tab`, a table gets one tab where it got `indent_size` tabs, or four without a size. Run the formatter once on a project that uses tabs. See [Configuration](https://github.com/nchaugen/tabletest-formatter#configuration-options)
- With the opening `"""` on a line of their own, as google-java-format writes them, the rows get the indent of that line. Run the formatter after the Java or Kotlin formatter
- Uses tabletest-parser 1.4.0 (was 1.3.0). A table with a `// @known-issue` comment that has no data row on the next line is left unchanged
### Fixed
- A string array whose table has an error is left unchanged. Before, its rows were padded with trailing spaces
- A table in a Java or Kotlin file with CRLF line endings keeps them. Before, its rows came back with LF

## [1.1.4] - 2026-12-08
### Changed
- Uses tabletest-parser 1.3.0 (was 1.2.1), which keeps a set as written
### Fixed
- A table with CRLF line endings keeps them: formatted rows came back with LF, while comment and blank lines kept CRLF
- A set keeps an element written twice: `{a, a, b}` became `{a, b}`, so formatting changed the text and not only its whitespace.
- Column widths now follow Unicode data and count each visible character once: flags, emoji joined with a zero-width joiner, emoji with a skin tone and keycaps take two columns (a joined family took six); text-style symbols such as ☀ take one; format characters such as the soft hyphen take none; Tangut, Nüshu and newer kana take two

## [1.1.3] - 2026-11-02
### Fixed
- String arrays: rows built from concatenated strings or constants are now left unchanged instead of being split into separate rows, which changed the test data (#55, thanks @bric3)

## [1.1.2] - 2026-07-18
### Fixed
- String arrays: comments between entries are now preserved — commented-out rows were previously reinserted as live table rows and descriptive comments deleted
- String arrays: empty-string entries are now kept as blank rows instead of being dropped
- CLI: crash (NullPointerException) when a file was given as a bare relative path like `tabletest-format Foo.java`
- CLI: a file that cannot be read (missing, unreadable, non-UTF-8) is now reported and skipped instead of aborting the whole run; directory walk errors report a friendly message instead of a stack trace
- CLI: file permissions (e.g. executable bit) are preserved when a file is rewritten
- CLI: `--version` now reports the actual build version instead of a stale hardcoded 0.1.0-SNAPSHOT
- String arrays: closing-quote alignment now accounts for wide characters (CJK, emoji), consistent with cell alignment
- Blank lines inside indented tables no longer get trailing whitespace, so the formatter stops fighting whitespace-trimming editors and hooks
- Kotlin raw strings whose table content starts immediately after the opening `\"""` with quote characters no longer confuse the extractor

## [1.1.1] - 2026-03-12
### Added
- Support quoted map keys, both single- and double-quoted

## [1.1.0] - 2026-03-09
### Added
- Support for Java string array syntax `@TableTest({"header | col", "val | val"})` alongside existing text block syntax
### Changed
- Lowered Java requirement from 21 to 17
### Removed
- `tabletest-formatter-spotless` module — TableTest formatting is now supported natively by [Spotless](https://github.com/diffplug/spotless)

## [1.0.1] - 2026-02-23
### Changed
- Merged config module into core so integrations only need a single Maven coordinate (`org.tabletest:tabletest-formatter-core`)

## [1.0.0] - 2026-02-17
### Added
- Support for reading indent style and size from .editorconfig
### Removed
- BREAKING: Removed config parameters for indent style and size, instead use .editorconfig to override defaults
### Changed
- Moved to new org.tabletest coordinates, please update your dependencies accordingly
### Fixed
- Corrected emoji display width calculation

## [0.1.0] - 2026-01-03
### Added
- **TableTest table formatting** for Java and Kotlin files (with `@TableTest` annotations), and standalone `.table` files
- **Column alignment** with proper spacing, Unicode/emoji width handling, and collection literal formatting
- **Command-line tool** for formatting files and directories with check mode for CI integration
- **Spotless integration** (Gradle) with configurable indentation and formatting options
- **Graceful error handling** that never breaks builds when encountering malformed tables
- **Indentation alignment**: Aligns tables relative to `@TableTest` annotation, preserving source indentation style (tabs/spaces) with configurable extra indentation
