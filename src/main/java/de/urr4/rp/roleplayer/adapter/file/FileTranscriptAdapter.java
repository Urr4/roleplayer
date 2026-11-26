package de.urr4.rp.roleplayer.adapter.file;

import de.urr4.rp.roleplayer.domain.port.out.TranscriptStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "storage.type", havingValue = "file")
public class FileTranscriptAdapter implements TranscriptStore {

    private final FileObjectStorage storage;

    public FileTranscriptAdapter(FileObjectStorage storage) {
        this.storage = storage;
    }

    @Override
    public String store(String objectKey, byte[] jsonBytes) {
        storage.write(objectKey, jsonBytes);
        return objectKey;
    }

    @Override
    public String presignedUrl(String objectKey) {
        return storage.urlFor(objectKey);
    }

    @Override
    public void delete(String objectKey) {
        storage.delete(objectKey);
    }
}
