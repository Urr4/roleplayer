package de.urr4.rp.roleplayer.adapter.file;

import de.urr4.rp.roleplayer.domain.port.out.PdfStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@ConditionalOnProperty(name = "storage.type", havingValue = "file")
public class FilePdfAdapter implements PdfStore {

    private final FileObjectStorage storage;

    public FilePdfAdapter(FileObjectStorage storage) {
        this.storage = storage;
    }

    @Override
    public String store(byte[] data) {
        String key = UUID.randomUUID() + ".pdf";
        storage.write(key, data);
        return key;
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
