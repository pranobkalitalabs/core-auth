package uk.co.pranobkalitalabs.auth.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import uk.co.pranobkalitalabs.auth.domain.entity.UserAccount;
import uk.co.pranobkalitalabs.auth.domain.enums.AuthProvider;

/**
 * Spring Data repository for {@link UserAccount}.
 *
 * <p>Emails are stored lower-cased, so exact matching is used. Usernames keep their original case and are
 * compared with {@code lower(...)}, which is backed by the {@code ux_users_username_lower} unique index.
 */
public interface UserAccountRepository extends JpaRepository<UserAccount, UUID> {

    Optional<UserAccount> findByEmail(String normalizedEmail);

    boolean existsByEmail(String normalizedEmail);

    @Query("select u from UserAccount u where lower(u.username) = lower(:username)")
    Optional<UserAccount> findByUsernameIgnoreCase(@Param("username") String username);

    @Query("select count(u) > 0 from UserAccount u where lower(u.username) = lower(:username)")
    boolean existsByUsernameIgnoreCase(@Param("username") String username);

    Optional<UserAccount> findByProviderAndProviderId(AuthProvider provider, String providerId);
}
