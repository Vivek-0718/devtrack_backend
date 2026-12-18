package com.devtrack.repository;

import com.devtrack.entity.User;
import com.devtrack.enums.UserRole;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface UserRepository extends JpaRepository<User, String> {
    User findByEmail(String email);
    boolean existsByEmail(String email);

    @Query("""
            select u from User u
            where u.role = :role
              and (
                :search = ''
                or lower(u.name) like lower(concat('%', :search, '%'))
                or lower(u.email) like lower(concat('%', :search, '%'))
              )
            order by u.name asc
            """)
    List<User> searchByRole(
            @Param("role") UserRole role,
            @Param("search") String search,
            Pageable pageable);
}
