package com.devtrack.repository;

import com.devtrack.entity.ProjectMember;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember,String> {

    // Get all project memberships belonging to a user.
    List<ProjectMember> findByUser_Id(String userId);

    // Get all members belonging to a particular project.
    List<ProjectMember> findByProject_Id(String projectId);

    // Check whether a user already belongs to a project.
    boolean existsByProject_IdAndUser_Id(
            String projectId,
            String userId
    );

    // Find a particular project membership.
    Optional<ProjectMember> findByProject_IdAndUser_Id(
            String projectId,
            String userId
    );

    // Delete a membership using project and user IDs.
    void deleteByProject_IdAndUser_Id(
            String projectId,
            String userId
    );
}
