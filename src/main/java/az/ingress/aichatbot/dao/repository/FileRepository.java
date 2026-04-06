package az.ingress.aichatbot.dao.repository;

import az.ingress.aichatbot.dao.entity.FileRequest;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FileRepository extends JpaRepository<FileRequest, String> {
}