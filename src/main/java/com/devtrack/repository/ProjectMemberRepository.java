package com.devtrack.repository;

import com.devtrack.entity.ProjectMember;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember,String> {
    List<ProjectMember> findByUser_Id(String userId);

    boolean existsByProject_IdAndUser_Id(
            String projectId,
            String userId
    );
}
