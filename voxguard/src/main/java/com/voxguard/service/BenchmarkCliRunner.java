package com.voxguard.service;

import com.voxguard.dto.BenchmarkResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

/**
 * CLI entry point for running the 100,000-call benchmark explicitly via:
 * --voxguard.benchmark.run=true
 * Never runs during normal web server startup.
 */
@Component
@ConditionalOnProperty(name = "voxguard.benchmark.run", havingValue = "true")
public class BenchmarkCliRunner implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(BenchmarkCliRunner.class);

    private final BenchmarkService benchmarkService;
    private final ApplicationContext applicationContext;
    private final int count;
    private final int chunkSize;
    private final long seed;
    private final String namespace;
    private final boolean resetNamespace;
    private final String outputFile;
    private final boolean exitAfterRun;

    public BenchmarkCliRunner(
        BenchmarkService benchmarkService,
        ApplicationContext applicationContext,
        @Value("${voxguard.benchmark.count:100000}") int count,
        @Value("${voxguard.benchmark.chunk-size:2000}") int chunkSize,
        @Value("${voxguard.benchmark.seed:42}") long seed,
        @Value("${voxguard.benchmark.namespace:BENCH-RUN-1}") String namespace,
        @Value("${voxguard.benchmark.reset-namespace:true}") boolean resetNamespace,
        @Value("${voxguard.benchmark.output-file:./data/benchmark-latest.json}") String outputFile,
        @Value("${voxguard.benchmark.exit-after-run:true}") boolean exitAfterRun
    ) {
        this.benchmarkService = benchmarkService;
        this.applicationContext = applicationContext;
        this.count = count;
        this.chunkSize = chunkSize;
        this.seed = seed;
        this.namespace = namespace;
        this.resetNamespace = resetNamespace;
        this.outputFile = outputFile;
        this.exitAfterRun = exitAfterRun;
    }

    @Override
    public void run(String... args) {
        log.info("Starting VoxGuard benchmark: targetCalls={}, chunkSize={}, namespace={}", count, chunkSize, namespace);
        BenchmarkResult result = benchmarkService.runBenchmark(
            count,
            chunkSize,
            seed,
            namespace,
            resetNamespace,
            outputFile
        );
        System.out.println("=== VOXGUARD BENCHMARK RESULT ===");
        System.out.printf("Namespace        : %s%n", result.namespace());
        System.out.printf("Target Calls     : %d%n", result.targetCalls());
        System.out.printf("Processed Calls  : %d%n", result.processedCalls());
        System.out.printf("Duplicate Calls  : %d%n", result.duplicateCalls());
        System.out.printf("Failed Calls     : %d%n", result.failedCalls());
        System.out.printf("Compliant Calls  : %d%n", result.compliantCalls());
        System.out.printf("Non-Compliant    : %d%n", result.nonCompliantCalls());
        System.out.printf("Total Violations : %d%n", result.totalViolations());
        System.out.printf("Duration (ms)    : %.2f ms%n", result.durationMs());
        System.out.printf("Duration (s)     : %.3f s%n", result.durationSeconds());
        System.out.printf("Throughput       : %.2f calls/sec%n", result.callsPerSecond());
        System.out.printf(
            "Runtime          : Java %s | %s (%s) | %d CPUs | MaxHeap %d MB%n",
            result.javaVersion(),
            result.osName(),
            result.osArch(),
            result.availableProcessors(),
            result.maxHeapMb()
        );
        System.out.println("=================================");

        if (exitAfterRun) {
            int code = SpringApplication.exit(applicationContext, () -> 0);
            System.exit(code);
        }
    }
}
