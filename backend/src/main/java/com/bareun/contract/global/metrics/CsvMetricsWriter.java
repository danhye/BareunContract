package com.bareun.contract.global.metrics;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import jakarta.annotation.PostConstruct;

@Component
public class CsvMetricsWriter {

    private static final String HEADER = "timestamp,mode,event,contractId,startAt,endAt,elapsedMs\n";

    @Value("${metrics.csv.path:metrics.csv}")
    private String csvPath;

    @Value("${metrics.mode:async}")
    private String mode;

    @Value("${metrics.csv.reset-on-startup:false}")
    private boolean resetOnStartup;

    @PostConstruct
    public void init() {
        if (!resetOnStartup) {
            return;
        }
        Path path = Path.of(csvPath);
        synchronized (this) {
            try {
                Files.writeString(path, HEADER, StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
            } catch (IOException e) {
                // ignore metrics failures
            }
        }
    }

    public void logEvent(String event, String contractId, long elapsedMs) {
        long endAt = Instant.now().toEpochMilli();
        long startAt = endAt - Math.max(0, elapsedMs);
        logEvent(event, contractId, startAt, endAt);
    }

    public void logEvent(String event, String contractId, long startAt, long endAt) {
        long elapsedMs = Math.max(0, endAt - startAt);
        String line = Instant.now() + "," + mode + "," + event + "," + contractId + "," + startAt + "," + endAt + "," + elapsedMs + "\n";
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
