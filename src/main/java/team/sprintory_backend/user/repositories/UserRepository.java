package team.sprintory_backend.user.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import team.sprintory_backend.user.models.User;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);

    /** Sets or clears the avatar (docs/images-docs.md); the old file goes with the nightly clean-up. */
    @Modifying(flushAutomatically = true)
    @Query("update User u set u.avatarKey = :key where u.id = :userId")
    int setAvatarKey(@Param("userId") Long userId, @Param("key") String key);
}
