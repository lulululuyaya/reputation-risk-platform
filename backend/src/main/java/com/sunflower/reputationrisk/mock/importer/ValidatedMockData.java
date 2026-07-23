package com.sunflower.reputationrisk.mock.importer;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

public record ValidatedMockData(Path directory, String batchCode, String manifestSha256,
                                Map<String, List<Map<String, String>>> rowsByFile) {
    public List<Map<String, String>> rows(String fileName) {
        List<Map<String, String>> rows = rowsByFile.get(fileName);
        if (rows == null) {
            throw new IllegalArgumentException("Unknown mock-data file: " + fileName);
        }
        return rows;
    }
}
