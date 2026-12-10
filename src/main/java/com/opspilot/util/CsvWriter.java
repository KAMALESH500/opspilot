package com.opspilot.util;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

/** Minimal RFC 4180 CSV builder with protection against spreadsheet formula injection. */
public final class CsvWriter {
    private final StringBuilder sb = new StringBuilder("﻿");   // BOM so Excel opens UTF-8 correctly

    public CsvWriter row(List<?> cells) {
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(cell(cells.get(i)));
        }
        sb.append("\r\n");
        return this;
    }

    public CsvWriter row(Object... cells) { return row(Arrays.asList(cells)); }   // asList allows null cells

    static String cell(Object value) {
        if (value == null) return "";
        String s = String.valueOf(value);
        if (!s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0 && !(value instanceof Number)) s = "'" + s;
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            s = "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    public byte[] toBytes() { return sb.toString().getBytes(StandardCharsets.UTF_8); }
}
