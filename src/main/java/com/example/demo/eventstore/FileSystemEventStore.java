package com.example.demo.eventstore;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;

@Repository
public class FileSystemEventStore {

    private final Path eventFile;
    private final ObjectMapper objectMapper;

    @Autowired
    public FileSystemEventStore(
            @Value("${app.event-store.path:data/event-store/events.ndjson}") String eventStorePath,
            ObjectMapper objectMapper
    ) {
        this(Path.of(eventStorePath), objectMapper);
    }

    FileSystemEventStore(Path eventFile, ObjectMapper objectMapper) {
        this.eventFile = eventFile;
        this.objectMapper = objectMapper.copy().findAndRegisterModules();
        initializeStorage();
    }

    public synchronized void append(StoredEvent event) {
        try {
            Files.writeString(
                    eventFile,
                    objectMapper.writeValueAsString(event) + System.lineSeparator(),
                    StandardOpenOption.CREATE,
                    StandardOpenOption.APPEND
            );
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to append event to " + eventFile, e);
        }
    }

    public synchronized List<StoredEvent> loadAll() {
        if (!Files.exists(eventFile)) {
            return List.of();
        }

        try {
            return Files.readAllLines(eventFile).stream()
                    .filter(line -> !line.isBlank())
                    .map(this::deserialize)
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read events from " + eventFile, e);
        }
    }

    private StoredEvent deserialize(String line) {
        try {
            return objectMapper.readValue(line, StoredEvent.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to deserialize stored event", e);
        }
    }

    private void initializeStorage() {
        try {
            Path parent = eventFile.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            if (Files.notExists(eventFile)) {
                Files.createFile(eventFile);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to initialize event store at " + eventFile, e);
        }
    }
}
