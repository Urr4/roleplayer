package de.urr4.rp.roleplayer.adapter.file;

import de.urr4.rp.roleplayer.domain.port.out.AudioStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "storage.type", havingValue = "file")
public class FileAudioAdapter implements AudioStore {

    private final FileObjectStorage storage;

    public FileAudioAdapter(FileObjectStorage storage) {
        this.storage = storage;
    }

    @Override
    public String store(String objectKey, byte[] data, String contentType) {
        storage.write(objectKey, data);
        return objectKey;
    }

    @Override
    public String presignedUrl(String objectKey) {
        return storage.urlFor(objectKey);
    }

    @Override
    public byte[] fetch(String objectKey) {
        return storage.read(objectKey);
    }

    @Override
    public void delete(String objectKey) {
        storage.delete(objectKey);
    }
}
