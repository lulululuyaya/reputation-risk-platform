package com.sunflower.reputationrisk.mock.importer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.nio.file.Path;

/** Deliberately opt-in runner; use only with both mock-local and mock-import profiles. */
@Component
@Profile("mock-import")
@ConditionalOnProperty(name = "mock.import.enabled", havingValue = "true")
public class MockDataImportRunner implements ApplicationRunner {
    private static final Logger LOGGER = LoggerFactory.getLogger(MockDataImportRunner.class);
    private final MockDataImportService importService;
    private final Path dataDirectory;
    private final boolean resetExistingSimulated;

    public MockDataImportRunner(MockDataImportService importService,
                                @Value("${mock.import.data-dir}") String dataDirectory,
                                @Value("${mock.import.reset-existing-simulated:false}") boolean resetExistingSimulated) {
        this.importService = importService;
        this.dataDirectory = Path.of(dataDirectory);
        this.resetExistingSimulated = resetExistingSimulated;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        if (resetExistingSimulated) {
            importService.resetAllSimulatedData();
            LOGGER.info("Cleared existing simulated data after development-database safety checks");
        }
        MockDataImportResult result = importService.importFrozenData(dataDirectory);
        LOGGER.info("Imported mock batch {} with {} rows", result.batchCode(), result.importedRecordCount());
    }
}
