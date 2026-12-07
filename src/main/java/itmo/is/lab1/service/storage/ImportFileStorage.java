package itmo.is.lab1.service.storage;

import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;

import java.io.InputStream;
import java.net.URI;
import java.time.Duration;

@ApplicationScoped
public class ImportFileStorage {

    private final String bucket = environment("S3_BUCKET", "ticket-imports");
    private S3Client s3;

    public void put(String key, byte[] content) {
        try {
            client().putObject(request -> request.bucket(bucket).key(key).contentType("application/octet-stream"),
                    RequestBody.fromBytes(content));
        } catch (SdkException | IllegalArgumentException exception) {
            throw new ImportFileStorageException("Could not store the import file", exception);
        }
    }

    public InputStream open(String key) {
        try {
            return client().getObject(request -> request.bucket(bucket).key(key));
        } catch (SdkException | IllegalArgumentException exception) {
            throw new ImportFileStorageException("Could not open the import file", exception);
        }
    }

    public void delete(String key) {
        try {
            client().deleteObject(request -> request.bucket(bucket).key(key));
        } catch (SdkException | IllegalArgumentException exception) {
            throw new ImportFileStorageException("Could not remove the import file", exception);
        }
    }

    private synchronized S3Client client() {
        if (s3 == null) {
            s3 = S3Client.builder()
                    .endpointOverride(URI.create(environment("S3_ENDPOINT", "http://127.0.0.1:3900")))
                    .region(Region.of(environment("S3_REGION", "garage")))
                    .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(
                            requireEnvironment("S3_ACCESS_KEY"), requireEnvironment("S3_SECRET_KEY"))))
                    .serviceConfiguration(S3Configuration.builder()
                            .pathStyleAccessEnabled(true)
                            .chunkedEncodingEnabled(false)
                            .expectContinueEnabled(false)
                            .build())
                    .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
                    .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
                    .httpClientBuilder(UrlConnectionHttpClient.builder()
                            .connectionTimeout(Duration.ofSeconds(2))
                            .socketTimeout(Duration.ofSeconds(5)))
                    .overrideConfiguration(configuration -> configuration
                            .apiCallAttemptTimeout(Duration.ofSeconds(6))
                            .apiCallTimeout(Duration.ofSeconds(12)))
                    .build();
        }
        return s3;
    }

    @PreDestroy
    synchronized void close() {
        if (s3 != null) {
            s3.close();
        }
    }

    private static String environment(String name, String defaultValue) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? defaultValue : value;
    }

    private static String requireEnvironment(String name) {
        String value = environment(name, null);
        if (value == null) {
            throw new ImportFileStorageException("Missing S3 configuration: " + name);
        }
        return value;
    }
}
