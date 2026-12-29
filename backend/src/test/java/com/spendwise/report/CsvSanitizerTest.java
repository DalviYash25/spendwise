package com.spendwise.report;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class CsvSanitizerTest {

    @ParameterizedTest
    @ValueSource(strings = {
        "=SUM(A1:A2)",
        "+cmd|' /C calc'!A0",
        "-100+200",
        "@SUM(1+1)",
        "\t=1+1",
        "\r=1+1",
        "\n=1+1",
        "   =HYPERLINK(\"http://evil\")",
        "  +1+1",
        "  -5",
        "\t@foo"
    })
    void neutralizesFormulaInjectionPayloads(String payload) {
        String escaped = CsvSanitizer.escapeCell(payload, true);
        if (escaped.startsWith("\"")) {
            assertThat(escaped).startsWith("\"'");
        } else {
            assertThat(escaped).startsWith("'");
        }
    }

    @Test
    void escapesCommasQuotesNewlinesAndPreservesUnicode() {
        assertThat(CsvSanitizer.escapeCell("Lunch, dinner", true)).isEqualTo("\"Lunch, dinner\"");
        assertThat(CsvSanitizer.escapeCell("Say \"hello\"", true)).isEqualTo("\"Say \"\"hello\"\"\"");
        assertThat(CsvSanitizer.escapeCell("Line1\nLine2", true)).isEqualTo("\"Line1\nLine2\"");
        assertThat(CsvSanitizer.escapeCell("Café पुणे ₹1,250.50", true)).isEqualTo("\"Café पुणे ₹1,250.50\"");
        assertThat(CsvSanitizer.escapeCell(null, true)).isEmpty();
    }

    @Test
    void doesNotCorruptTrustedNumericAndDateColumns() {
        assertThat(CsvSanitizer.escapeCell("2026-12-29", false)).isEqualTo("2026-12-29");
        assertThat(CsvSanitizer.escapeCell("1250.50", false)).isEqualTo("1250.50");
        assertThat(CsvSanitizer.escapeCell("-450.00", false)).isEqualTo("-450.00");
        assertThat(CsvSanitizer.escapeCell("EXPENSE", false)).isEqualTo("EXPENSE");
    }
}
