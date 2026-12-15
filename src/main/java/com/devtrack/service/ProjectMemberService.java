package com.devtrack.service;

import com.devtrack.dto.UserResponseDto;
import com.devtrack.entity.Project;
import com.devtrack.entity.ProjectMember;
import com.devtrack.entity.User;
import com.devtrack.enums.UserRole;
import com.devtrack.exception.ResourceNotFoundException;
import com.devtrack.mapper.UserMapper;
import com.devtrack.repository.ProjectMemberRepository;
import com.devtrack.repository.ProjectRepository;
import com.devtrack.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ProjectMemberService {

    private final ProjectMemberRepository projectMemberRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final ProjectService projectService;
    private final UserMapper userMapper;

    public ProjectMemberService(ProjectMemberRepository projectMemberRepository, ProjectRepository projectRepository, UserRepository userRepository, ProjectService projectService, UserMapper userMapper) {
        this.projectMemberRepository = projectMemberRepository;
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.projectService = projectService;
        this.userMapper = userMapper;
    }

    @Transactional
    public void addMember(String projectId, String userId) {

        User currentUser = projectService.getCurrentUser();

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Project not found"));

        // Only ADMIN or owning MANAGER can manage members.
        projectService.checkProjectManagementAccess(project, currentUser);

        User developer = userRepository.findById(userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        if (developer.getRole() != UserRole.DEVELOPER) {
            throw new IllegalArgumentException(
                    "Only developers can be added to a project"
            );
        }

        if (projectMemberRepository
                .existsByProject_IdAndUser_Id(projectId, userId)) {
            throw new IllegalArgumentException(
                    "Developer is already a project member"
            );
        }

        ProjectMember member = new ProjectMember();
        member.setProject(project);
        member.setUser(developer);
        member.setJoinedAt(LocalDateTime.now());

        projectMemberRepository.save(member);
    }

    @Transactional
    public void removeMember(String projectId, String userId) {

        // Get currently authenticated user.
        User currentUser = projectService.getCurrentUser();

        // Find project.
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Project not found"));

        // Check whether current user can manage this project.
        projectService.checkProjectManagementAccess(project, currentUser);

        // Find the target user.
        User developer = userRepository.findById(userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("User not found"));

        // Only developers can be removed through this endpoint.
        if (developer.getRole() != UserRole.DEVELOPER) {
            throw new IllegalArgumentException(
                    "Only developers can be removed from a project"
            );
        }

        // Check whether developer belongs to this project.
        ProjectMember member = projectMemberRepository
                .findByProject_IdAndUser_Id(projectId, userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Developer is not a member of this project"
                        ));

        // Remove membership.
        projectMemberRepository.delete(member);
    }

    @Transactional(readOnly = true)
    public List<UserResponseDto> getProjectMembers(String projectId) {

        // Get authenticated user.
        User currentUser = projectService.getCurrentUser();
        // Find project.
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Project not found"));

        // Verify project access.
        projectService.checkProjectAccess(project, currentUser);

        // Get all project memberships.
        List<ProjectMember> members =
                projectMemberRepository.findByProject_Id(projectId);

        // Convert User entities into response DTOs.
        return members.stream()
                .map(ProjectMember::getUser)
                .map(userMapper::toResponse)
                .toList();
    }
}
