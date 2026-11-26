package de.urr4.rp.roleplayer.adapter.file;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileObjectStorageTest {

    @TempDir
    Path dir;

    @Test
    void writesReadsAndDeletesNestedKeys() {
        FileObjectStorage storage = new FileObjectStorage(dir.toString());
        byte[] data = {1, 2, 3};

        storage.write("chronicle/2026/audio.webm", data);

        assertTrue(storage.exists("chronicle/2026/audio.webm"));
        assertArrayEquals(data, storage.read("chronicle/2026/audio.webm"));
        storage.delete("chronicle/2026/audio.webm");
        assertFalse(storage.exists("chronicle/2026/audio.webm"));
        storage.delete("chronicle/2026/audio.webm");
    }

    @Test
    void rejectsKeysOutsideTheStorageDirectory() {
        FileObjectStorage storage = new FileObjectStorage(dir.toString());

        assertThrows(IllegalArgumentException.class, () -> storage.write("../escape.txt", new byte[]{1}));
        assertThrows(IllegalArgumentException.class, () -> storage.read("/etc/passwd"));
    }
}
