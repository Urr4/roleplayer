package de.urr4.rp.roleplayer.adapter.file;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.HandlerMapping;

import java.net.URLConnection;

/** Serves stored objects (e.g. character sheet PDFs) same-origin over the app's own HTTPS port. */
@RestController
@ConditionalOnProperty(name = "storage.type", havingValue = "file")
public class FileObjectController {

    private final FileObjectStorage storage;

    public FileObjectController(FileObjectStorage storage) {
        this.storage = storage;
    }

    @GetMapping("/api/files/**")
    public ResponseEntity<ByteArrayResource> get(HttpServletRequest request) {
        String path = (String) request.getAttribute(HandlerMapping.PATH_WITHIN_HANDLER_MAPPING_ATTRIBUTE);
        String key = path.substring(FileObjectStorage.URL_PREFIX.length());
        try {
            if (key.isBlank() || !storage.exists(key)) {
                return ResponseEntity.notFound().build();
            }
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
        byte[] data = storage.read(key);
        String guessed = URLConnection.guessContentTypeFromName(key);
        MediaType type = key.endsWith(".pdf") ? MediaType.APPLICATION_PDF
                : guessed != null ? MediaType.parseMediaType(guessed) : MediaType.APPLICATION_OCTET_STREAM;
        return ResponseEntity.ok().contentType(type).contentLength(data.length).body(new ByteArrayResource(data));
    }
}
