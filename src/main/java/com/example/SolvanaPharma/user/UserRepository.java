package com.example.SolvanaPharma.user;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Integer> {
    @EntityGraph(attributePaths = {"site", "region", "supplier"})
    @Query("""
            select u from User u
            where (lower(concat(u.firstName, ' ', u.lastName)) like lower(concat('%', :q, '%'))
                or lower(u.email) like lower(concat('%', :q, '%')))
                and (:role is null or u.role = :role)
                and (:status is null or u.status = :status)
                and (:siteId is null or u.site.idSite = :siteId)
                and (:regionId is null or u.region.id = :regionId)
                and (:supplierId is null or u.supplier.idSupplier = :supplierId)
            order by u.idUser
            """)
    Slice<User> search(String q, Role role, UserStatus status, Integer siteId, Integer regionId,
                       Integer supplierId, Pageable pageable);

    @Query(value = """
            select id_user from users where role = 'ADMIN' and status = 'ACTIVE'
            order by id_user for update
            """, nativeQuery = true)
    List<Integer> lockActiveAdmins();

    @Query("select u from User u where lower(trim(u.email)) = lower(:email)")
    List<User> matchingEmail(String email);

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
