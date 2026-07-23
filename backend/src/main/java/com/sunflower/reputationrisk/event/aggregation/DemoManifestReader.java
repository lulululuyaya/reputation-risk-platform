package com.sunflower.reputationrisk.event.aggregation;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Reads the frozen M2 demo manifest; no database labels are accepted by this boundary. */
public class DemoManifestReader {
    public DemoManifest read(String configuredPath) {
        Path path = resolve(configuredPath);
        try {
            List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
            if (lines.isEmpty() || !"content_id".equals(lines.getFirst().split(",", -1)[0].trim())) {
                throw new IllegalArgumentException("demo manifest must begin with a content_id CSV header: " + path);
            }
            List<Long> ids = new ArrayList<>();
            Set<Long> unique = new LinkedHashSet<>();
            for (int index = 1; index < lines.size(); index++) {
                String line = lines.get(index).trim();
                if (line.isEmpty()) continue;
                String firstColumn = line.split(",", -1)[0].trim();
                try {
                    long id = Long.parseLong(firstColumn);
                    if (id < 1 || !unique.add(id)) throw new IllegalArgumentException("duplicate or invalid content_id at CSV line " + (index + 1));
                    ids.add(id);
                } catch (NumberFormatException exception) {
                    throw new IllegalArgumentException("invalid content_id at CSV line " + (index + 1), exception);
                }
            }
            if (ids.isEmpty()) throw new IllegalArgumentException("demo manifest contains no content_id values: " + path);
            return new DemoManifest(path, List.copyOf(ids), sha256(Files.readAllBytes(path)));
        } catch (IOException exception) {
            throw new IllegalStateException("cannot read demo manifest: " + configuredPath, exception);
        }
    }

    private Path resolve(String configuredPath) {
        Path direct = Path.of(configuredPath).normalize();
        if (Files.isRegularFile(direct)) return direct;
        Path backendRelative = Path.of("..").resolve(configuredPath).normalize();
        if (Files.isRegularFile(backendRelative)) return backendRelative;
        throw new IllegalArgumentException("demo manifest does not exist: " + configuredPath);
    }

    private String sha256(byte[] bytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            StringBuilder hex = new StringBuilder();
            for (byte value : digest) hex.append(String.format("%02x", value));
            return hex.toString();
        } catch (NoSuchAlgorithmException exception) { throw new IllegalStateException(exception); }
    }

    public record DemoManifest(Path path, List<Long> contentIds, String sha256) { }
}
