package com.group3.nonthaburi.population.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.auto-load", havingValue = "true", matchIfMissing = true)
public class PopulationStartupLoader implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(PopulationStartupLoader.class);
    private static final int MAX_ATTEMPTS = 3;

    private final PopulationService populationService;
    private final long retryDelayMillis;

    public PopulationStartupLoader(
            PopulationService populationService,
            @Value("${app.auto-load.retry-delay-ms:10000}") long retryDelayMillis) {
        this.populationService = populationService;
        this.retryDelayMillis = retryDelayMillis;
    }

    @Override
    public void run(ApplicationArguments args) {
        Thread loaderThread = new Thread(this::loadWithRetries, "population-auto-loader");
        loaderThread.setDaemon(true);
        loaderThread.start();
    }

    void loadWithRetries() {
        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                PopulationDataProvider.LoadResult result = populationService.reload();
                if (result.usedSnapshotData()) {
                    log.warn("Loaded {} population records from the bundled snapshot; startup retries are skipped.",
                            result.records().size());
                    return;
                }
                if (result.usedSampleData()) {
                    throw new IllegalStateException(result.errorMessage() == null
                            ? "Population API failed; sample data is in use."
                            : result.errorMessage());
                }
                log.info("Loaded {} population records automatically.", result.records().size());
                return;
            } catch (RuntimeException exception) {
                log.error("Automatic population load failed (attempt {}/{}).",
                        attempt, MAX_ATTEMPTS, exception);
                if (attempt == MAX_ATTEMPTS) {
                    return;
                }

                populationService.markLoading();
                try {
                    Thread.sleep(retryDelayMillis);
                } catch (InterruptedException interruptedException) {
                    Thread.currentThread().interrupt();
                    populationService.markFailed("Automatic population loading was interrupted.");
                    log.error("Automatic population loading stopped because its thread was interrupted.",
                            interruptedException);
                    return;
                }
            }
        }
    }
}
