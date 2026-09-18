package de.urr4.rp.roleplayer.adapter.minio;

import de.urr4.rp.roleplayer.domain.port.out.PdfStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

import java.time.Duration;
import java.util.UUID;

@Component
@ConditionalOnProperty(name = "storage.type", havingValue = "minio")
public class MinioPdfAdapter implements PdfStore {

    private final S3Client s3Client;
    private final S3Presigner presigner;
    private final String bucket;
    private final MinioBucketReadiness.LazyBucket lazyBucket;

    public MinioPdfAdapter(S3Client s3Client, S3Presigner presigner, @Value("${minio.bucket}") String bucket) {
        this.s3Client = s3Client;
        this.presigner = presigner;
        this.bucket = bucket;
        this.lazyBucket = new MinioBucketReadiness.LazyBucket(s3Client, bucket);
    }

    @Override
    public String store(byte[] data) {
        lazyBucket.ensureReady();
        String objectKey = UUID.randomUUID() + ".pdf";
        s3Client.putObject(
                PutObjectRequest.builder()
                        .bucket(bucket)
                        .key(objectKey)
                        .contentType("application/pdf")
                        .contentLength((long) data.length)
                        .build(),
                RequestBody.fromBytes(data));
        return objectKey;
    }

    @Override
    public String presignedUrl(String objectKey) {
        GetObjectRequest getRequest = GetObjectRequest.builder()
                .bucket(bucket)
                .key(objectKey)
                .build();
        GetObjectPresignRequest presignRequest = GetObjectPresignRequest.builder()
                .signatureDuration(Duration.ofHours(24))
                .getObjectRequest(getRequest)
                .build();
        return presigner.presignGetObject(presignRequest).url().toString();
    }

    @Override
    public void delete(String objectKey) {
        lazyBucket.ensureReady();
        s3Client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(objectKey).build());
    }
}
