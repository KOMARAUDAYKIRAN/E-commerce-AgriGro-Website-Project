package com.agriBazaar.backend.repositories;


import com.agriBazaar.backend.entities.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, Long> {
    // Serialize cart mutations and checkout for one authenticated user, including cart creation.
    @Query(value = "SELECT id FROM users WHERE id = :id FOR UPDATE", nativeQuery = true)
    Optional<Long> lockUserId(@Param("id") Long id);

    Optional<User> findByEmail(String mail);

    Optional<User> findByUsername(String username);
}
