package itmo.is.lab1.service.storage;

public class ImportFileStorageException extends RuntimeException {
    public ImportFileStorageException(String message) {
        super(message);
    }

    public ImportFileStorageException(String message, Throwable cause) {
        super(message, cause);
    }
}
