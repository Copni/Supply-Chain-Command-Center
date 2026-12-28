package com.example.SolvanaPharma.user;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Integer> {
    @EntityGraph(attributePaths = {"site", "site.region", "region", "supplier"})
    Optional<User> findByEmail(String email);

    @Override
    @EntityGraph(attributePaths = {"site", "site.region", "region", "supplier"})
    Optional<User> findById(Integer id);

    @Transactional
    @Modifying
    @Query("update User u set u.lastLogin = :date where u.idUser = :id and u.status = :status")
    void updateLastLogin(@Param("id") Integer id, @Param("date") LocalDateTime date,
                         @Param("status") UserStatus status);
}
