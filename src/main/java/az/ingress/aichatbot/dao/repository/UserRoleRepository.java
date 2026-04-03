package az.ingress.aichatbot.dao.repository;

import az.ingress.aichatbot.dao.entity.Role;
import az.ingress.aichatbot.dao.entity.UserEntity;
import az.ingress.aichatbot.dao.entity.UserRoleEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface UserRoleRepository extends JpaRepository<UserRoleEntity, Long> {

    Optional<UserRoleEntity> findByName(Role role);

    @Query("""
                SELECT CASE WHEN COUNT(u) > 0 THEN TRUE ELSE FALSE END
                FROM UserEntity u
                JOIN u.roles r
                WHERE u = :user AND r.name = :role
            """)
    boolean existsByUserAndRole(UserEntity user, Role role);
}
