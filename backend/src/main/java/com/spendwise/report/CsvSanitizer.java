package com.spendwise.report;

/**
 * RFC-4180 CSV encoder with spreadsheet formula-injection neutralization
 * for user-controlled text columns.
 */
public final class CsvSanitizer {

    private CsvSanitizer() {
    }

    public static String escapeCell(String rawValue, boolean neutralizeFormulas) {
        if (rawValue == null) {
            return "";
        }
        String value = neutralizeFormulas ? neutralizeFormula(rawValue) : rawValue;
        boolean needsQuoting = value.indexOf(',') >= 0
            || value.indexOf('"') >= 0
            || value.indexOf('\r') >= 0
            || value.indexOf('\n') >= 0;
        if (!needsQuoting) {
            return value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    public static String neutralizeFormula(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        char first = value.charAt(0);
        if (isFormulaStart(first) || first == '\t' || first == '\r' || first == '\n') {
            return "'" + value;
        }
        // Also neutralize leading whitespace followed by a formula trigger (=, +, -, @).
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (!Character.isWhitespace(c)) {
                if (isFormulaStart(c)) {
                    return "'" + value;
                }
                break;
            }
        }
        return value;
    }

    private static boolean isFormulaStart(char c) {
        return c == '=' || c == '+' || c == '-' || c == '@';
    }
}
