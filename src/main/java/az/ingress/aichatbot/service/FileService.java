package az.ingress.aichatbot.service;


import az.ingress.aichatbot.dao.entity.FileRequest;
import az.ingress.aichatbot.dao.repository.FileRepository;
import az.ingress.aichatbot.exceptions.FileUpdateException;
import com.google.auth.Credentials;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.storage.BlobId;
import com.google.cloud.storage.BlobInfo;
import com.google.cloud.storage.Storage;
import com.google.cloud.storage.StorageOptions;
import jakarta.transaction.Transactional;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;
import java.util.UUID;

import static lombok.AccessLevel.PRIVATE;

@Slf4j
@Service
@FieldDefaults(makeFinal = true, level = PRIVATE)
public class FileService {

    FileRepository fileRepository;
    String bucketName;
    String imageUrl;

    public FileService(
            @Value("${firebase.bucket-name}") String bucketName,
            @Value("${firebase.image-url}") String imageUrl,
            FileRepository fileRepository) {
        this.bucketName = bucketName;
        this.imageUrl = imageUrl;
        this.fileRepository = fileRepository;
    }

    private Storage getStorage() throws IOException {
        ClassPathResource serviceAccount = new ClassPathResource("fir-project.json");
        try (InputStream inputStream = serviceAccount.getInputStream()) {
            Credentials credentials = GoogleCredentials.fromStream(inputStream);
            return StorageOptions.newBuilder()
                    .setCredentials(credentials)
                    .build()
                    .getService();
        }
    }

    private String generateFileName(String id, String extension) {
        return id + "." + extension;
    }

    // ================= UPLOAD NEW FILE =================
    @Transactional
    public String uploadFile(MultipartFile file) {
        try {
            String extension = Objects.requireNonNull(
                    StringUtils.getFilenameExtension(file.getOriginalFilename())
            );

            String fileName = generateFileName(UUID.randomUUID().toString(), extension);

            uploadToGcp(file, fileName);

            FileRequest entity = new FileRequest();
            entity.setFileName(fileName);
            entity.setImageUrl(String.format(imageUrl, fileName));

            FileRequest saved = fileRepository.save(entity);
            return saved.getImageUrl();

        } catch (Exception e) {
            log.error("File upload failed", e);
            throw new FileUpdateException("ERROR_FILE_UPLOAD", "File upload failed");
        }
    }

    // ================= DELETE =================
    @Transactional
    public void deleteFile(String id) {
        fileRepository.deleteById(id);
        log.info("File deleted id={}", id);
    }

    // ================= GCP UPLOAD =================
    private void uploadToGcp(MultipartFile file, String fileName) throws IOException {
        BlobId blobId = BlobId.of(bucketName, fileName);
        BlobInfo blobInfo = BlobInfo.newBuilder(blobId)
                .setContentType(file.getContentType())
                .build();

        getStorage().create(blobInfo, file.getBytes());
    }
}
