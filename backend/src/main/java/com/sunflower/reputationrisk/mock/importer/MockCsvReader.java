package com.sunflower.reputationrisk.mock.importer;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Minimal RFC 4180 reader for the frozen mock-data files. */
public final class MockCsvReader {

    public List<Map<String, String>> read(Path csvFile) {
        try {
            List<List<String>> records = parse(Files.readString(csvFile, StandardCharsets.UTF_8));
            if (records.isEmpty()) {
                throw new MockDataValidationException("CSV is empty: " + csvFile.getFileName());
            }
            List<String> header = records.getFirst();
            Set<String> uniqueHeaders = new LinkedHashSet<>(header);
            if (uniqueHeaders.size() != header.size() || header.stream().anyMatch(String::isBlank)) {
                throw new MockDataValidationException("CSV has duplicate or blank headers: " + csvFile.getFileName());
            }
            List<Map<String, String>> rows = new ArrayList<>();
            for (int rowIndex = 1; rowIndex < records.size(); rowIndex++) {
                List<String> values = records.get(rowIndex);
                if (values.size() != header.size()) {
                    throw new MockDataValidationException("CSV column count mismatch in " + csvFile.getFileName()
                            + " at row " + (rowIndex + 1));
                }
                Map<String, String> row = new LinkedHashMap<>();
                for (int columnIndex = 0; columnIndex < header.size(); columnIndex++) {
                    row.put(header.get(columnIndex), values.get(columnIndex));
                }
                rows.add(row);
            }
            return List.copyOf(rows);
        } catch (IOException exception) {
            throw new MockDataValidationException("Cannot read CSV: " + csvFile, exception);
        }
    }

    private List<List<String>> parse(String input) {
        List<List<String>> records = new ArrayList<>();
        List<String> record = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        boolean atFieldStart = true;

        for (int index = 0; index < input.length(); index++) {
            char character = input.charAt(index);
            if (quoted) {
                if (character == '"') {
                    if (index + 1 < input.length() && input.charAt(index + 1) == '"') {
                        field.append('"');
                        index++;
                    } else {
                        quoted = false;
                    }
                } else {
                    field.append(character);
                }
                continue;
            }
            if (character == '"') {
                if (!atFieldStart) {
                    throw new MockDataValidationException("Unexpected quote in CSV field");
                }
                quoted = true;
                atFieldStart = false;
            } else if (character == ',') {
                record.add(field.toString());
                field.setLength(0);
                atFieldStart = true;
            } else if (character == '\n' || character == '\r') {
                if (character == '\r' && index + 1 < input.length() && input.charAt(index + 1) == '\n') {
                    index++;
                }
                record.add(field.toString());
                records.add(List.copyOf(record));
                record.clear();
                field.setLength(0);
                atFieldStart = true;
            } else {
                field.append(character);
                atFieldStart = false;
            }
        }
        if (quoted) {
            throw new MockDataValidationException("Unterminated quoted CSV field");
        }
        if (!record.isEmpty() || field.length() > 0 || !atFieldStart) {
            record.add(field.toString());
            records.add(List.copyOf(record));
        }
        return records;
    }
}
