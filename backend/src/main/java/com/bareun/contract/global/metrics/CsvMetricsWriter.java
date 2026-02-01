package com.bareun.contract.global.metrics;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;

@Component
public class CsvMetricsWriter {

    private static final String HEADER = "timestamp,mode,event,contractId,elapsedMs\n";

    @Value("${metrics.csv.path:metrics.csv}")
    private String csvPath;

    @Value("${metrics.mode:async}")
    private String mode;

    public void logEvent(String event, String contractId, long elapsedMs) {
        String line = Instant.now() + "," + mode + "," + event + "," + contractId + "," + elapsedMs + "\n";
        Path path = Path.of(csvPath);
        synchronized (this) {
            try {
                if (!Files.exists(path)) {
                    Files.writeString(path, HEADER, StandardCharsets.UTF_8,
                            StandardOpenOption.CREATE, StandardOpenOption.WRITE);
                }
                Files.writeString(path, line, StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.APPEND);
            } catch (IOException e) {
                // ignore metrics failures
            }
        }
    }
}
