package com.sunflower.reputationrisk.mock.importer;

import java.util.Map;

public record MockDataImportResult(String batchCode, String manifestSha256, Map<String, Integer> tableCounts,
                                   int importedRecordCount) {
}
