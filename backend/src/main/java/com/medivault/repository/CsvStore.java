package com.medivault.repository;

import com.medivault.util.CsvUtil;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

/**
 * Thread-safe CSV file persistence helper.
 * Uses DATA_DIR environment variable (defaults to "data") and writes atomically via temp files.
 */
public class CsvStore {
    private final Path dataDir;

    public CsvStore() {
        String envDir = System.getenv("DATA_DIR");
        String dir = (envDir != null && !envDir.isBlank()) ? envDir.trim() : "data";
        this.dataDir = Paths.get(dir);
        ensureDirectory();
    }

    public CsvStore(Path customDir) {
        this.dataDir = customDir;
        ensureDirectory();
    }

    private void ensureDirectory() {
        try {
            Files.createDirectories(dataDir);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to create storage directory: " + dataDir, e);
        }
    }

    public synchronized Path ensureCsvFile(String filename, List<String> headers) {
        Path file = dataDir.resolve(filename);
        if (!Files.exists(file)) {
            writeRows(filename, headers, List.of());
        }
        return file;
    }

    public synchronized List<List<String>> readRows(String filename, List<String> headers) {
        Path file = ensureCsvFile(filename, headers);
        List<List<String>> rows = new ArrayList<>();
        try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            String line;
            boolean firstLine = true;
            while ((line = reader.readLine()) != null) {
                if (firstLine) {
                    firstLine = false;
                    continue; // skip header
                }
                if (line.isBlank()) continue;
                rows.add(CsvUtil.parseLine(line));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read CSV file: " + file, e);
        }
        return rows;
    }

    public synchronized void writeRows(String filename, List<String> headers, List<List<String>> rows) {
        ensureDirectory();
        Path target = dataDir.resolve(filename);
        Path temp = dataDir.resolve(filename + ".tmp");
        try (BufferedWriter writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
            writer.write(CsvUtil.formatRow(headers));
            writer.newLine();
            for (List<String> row : rows) {
                writer.write(CsvUtil.formatRow(row));
                writer.newLine();
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to write temporary CSV file: " + temp, e);
        }

        try {
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            try {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ex) {
                throw new IllegalStateException("Failed to replace CSV file: " + target, ex);
            }
        } catch (IOException e) {
            throw new IllegalStateException("Failed to move CSV file into place: " + target, e);
        }
    }

    public Path getDataDir() {
        return dataDir;
    }
}
