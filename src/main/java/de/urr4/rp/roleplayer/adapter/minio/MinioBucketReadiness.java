package de.urr4.rp.roleplayer.adapter.minio;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;

import java.time.Duration;

/**
 * Shared "ensure bucket exists" logic for the MinIO adapters, with a retry
 * backoff. `docker stack deploy` only orders container starts via
 * {@code depends_on} - it does not wait for MinIO to actually be reachable
 * (Swarm mode has no readiness-gate equivalent) - so MinIO's listener may
 * still be starting up, or take longer than expected, well after the app
 * has started.
 *
 * <p>Bucket readiness is intentionally NOT checked eagerly in the adapter
 * constructors: doing so ties the whole Spring context's startup to MinIO's
 * availability, so if MinIO is unreachable for longer than the retry budget
 * (or has its own startup problem), the entire app crashes and Swarm pauses
 * the rollout - even though only file-storage features actually depend on
 * MinIO. Instead, callers should use {@link LazyBucket} to defer and cache
 * the readiness check until the first real storage operation, so the app
 * always starts regardless of MinIO's state.
 */
final class MinioBucketReadiness {

    private static final Logger log = LoggerFactory.getLogger(MinioBucketReadiness.class);

    static final int DEFAULT_MAX_ATTEMPTS = 12;
    static final Duration DEFAULT_RETRY_DELAY = Duration.ofSeconds(5);

    private MinioBucketReadiness() {
    }

    static void ensureBucketExists(S3Client s3Client, String bucket) {
        ensureBucketExists(s3Client, bucket, DEFAULT_MAX_ATTEMPTS, DEFAULT_RETRY_DELAY);
    }

    static void ensureBucketExists(S3Client s3Client, String bucket, int maxAttempts, Duration retryDelay) {
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                headOrCreateBucket(s3Client, bucket);
                return;
            } catch (SdkException e) {
                if (attempt == maxAttempts) {
                    throw new IllegalStateException("MinIO bucket '" + bucket + "' was still not reachable after "
                            + maxAttempts + " attempts (" + maxAttempts * retryDelay.toSeconds()
                            + "s total) - is the minio service up and reachable?", e);
                }
                log.warn("MinIO not reachable yet (attempt {}/{}) - retrying in {}s: {}", attempt, maxAttempts,
                        retryDelay.toSeconds(), e.getMessage());
                sleepQuietly(retryDelay);
            }
        }
    }

    private static void headOrCreateBucket(S3Client s3Client, String bucket) {
        try {
            s3Client.headBucket(HeadBucketRequest.builder().bucket(bucket).build());
        } catch (NoSuchBucketException e) {
            s3Client.createBucket(CreateBucketRequest.builder().bucket(bucket).build());
        }
    }

    private static void sleepQuietly(Duration duration) {
        try {
            Thread.sleep(duration.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for MinIO to become reachable", e);
        }
    }

    /**
     * Defers the (potentially slow/retrying) bucket-exists check until the
     * first real storage operation, instead of running it eagerly in an
     * adapter's constructor. This keeps MinIO's availability from gating
     * Spring context startup: the app boots normally even if MinIO is not
     * (yet) reachable, and only the first actual storage call pays the
     * retry cost / fails if MinIO is truly down. Once successful, the check
     * is cached for the lifetime of the adapter bean.
     */
    static final class LazyBucket {
        private final S3Client s3Client;
        private final String bucket;
        private final int maxAttempts;
        private final Duration retryDelay;
        private volatile boolean ready = false;

        LazyBucket(S3Client s3Client, String bucket) {
            this(s3Client, bucket, DEFAULT_MAX_ATTEMPTS, DEFAULT_RETRY_DELAY);
        }

        // Package-private overload so tests can use a much shorter backoff
        // than the production defaults instead of waiting up to a minute.
        LazyBucket(S3Client s3Client, String bucket, int maxAttempts, Duration retryDelay) {
            this.s3Client = s3Client;
            this.bucket = bucket;
            this.maxAttempts = maxAttempts;
            this.retryDelay = retryDelay;
        }

        void ensureReady() {
            if (ready) {
                return;
            }
            synchronized (this) {
                if (!ready) {
                    ensureBucketExists(s3Client, bucket, maxAttempts, retryDelay);
                    ready = true;
                }
            }
        }
    }
}
