package de.urr4.rp.roleplayer.adapter.file;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

/**
 * Stores objects as plain files below {@code storage.dir}. The object key is the
 * relative path, so the directory can be backed up and inspected with ordinary
 * file tools.
 */
@Component
@ConditionalOnProperty(name = "storage.type", havingValue = "file")
public class FileObjectStorage {

    public static final String URL_PREFIX = "/api/files/";

    private final Path root;

    public FileObjectStorage(@Value("${storage.dir}") String dir) {
        this.root = Path.of(dir).toAbsolutePath().normalize();
    }

    public void write(String key, byte[] data) {
        Path target = resolve(key);
        try {
            Files.createDirectories(target.getParent());
            Path tmp = Files.createTempFile(target.getParent(), ".upload-", ".tmp");
            Files.write(tmp, data, StandardOpenOption.TRUNCATE_EXISTING);
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to store object " + key, e);
        }
    }

    public byte[] read(String key) {
        try {
            return Files.readAllBytes(resolve(key));
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read object " + key, e);
        }
    }

    public boolean exists(String key) {
        return Files.isRegularFile(resolve(key));
    }

    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (NoSuchFileException ignored) {
            // already gone
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to delete object " + key, e);
        }
    }

    public String urlFor(String key) {
        return URL_PREFIX + key;
    }

    private Path resolve(String key) {
        Path path = root.resolve(key).normalize();
        if (!path.startsWith(root) || path.equals(root)) {
            throw new IllegalArgumentException("Invalid object key: " + key);
        }
        return path;
    }
}
