package com.devtrack.service;

import com.devtrack.dto.ProjectRequestDto;
import com.devtrack.dto.ProjectResponseDto;
import com.devtrack.entity.Project;
import com.devtrack.entity.User;
import com.devtrack.enums.UserRole;
import com.devtrack.exception.ResourceNotFoundException;
import com.devtrack.repository.ProjectMemberRepository;
import com.devtrack.repository.ProjectRepository;
import com.devtrack.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

@Service
public class ProjectService {
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final ProjectMemberRepository projectMemberRepository;

    public ProjectService(ProjectRepository projectRepository, UserRepository userRepository, ProjectMemberRepository projectMemberRepository) {
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.projectMemberRepository = projectMemberRepository;
    }

    public User getCurrentUser() {
        String email = SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getName();
        return userRepository.findByEmail(email);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ProjectResponseDto createProject(ProjectRequestDto request){
        User currentUser = getCurrentUser();

        Project project = new Project();

        project.setName(request.getName());
        project.setDescription(request.getDescription());
        project.setOwner(currentUser);

        Project savedProject = projectRepository.save(project);

        return new ProjectResponseDto(
                savedProject.getId(),
                savedProject.getName(),
                savedProject.getDescription(),
                savedProject.getOwner().getId(),
                savedProject.getOwner().getName()
        );
    }
    public void checkProjectAccess(Project project, User user) {

        // ADMIN can access every project.
        if (user.getRole() == UserRole.ADMIN) {
            return;
        }

        // MANAGER can access projects they own.
        if (user.getRole() == UserRole.MANAGER &&
                project.getOwner().getId().equals(user.getId())) {
            return;
        }

        // DEVELOPER can access projects where they are members.
        if (user.getRole() == UserRole.DEVELOPER &&
                isProjectMember(project, user)) {
            return;
        }

        throw new AccessDeniedException(
                "You don't have permission to access this project"
        );
    }
    public boolean isProjectMember(Project project, User user) {
        return projectMemberRepository.existsByProject_IdAndUser_Id(
                project.getId(),
                user.getId()
        );
    }

    public void checkDeveloperMembership(
            Project project,
            User developer) {

        if (!developer.getRole().equals(UserRole.DEVELOPER)) {
            throw new IllegalArgumentException(
                    "Only developers can be assigned tasks"
            );
        }

        if (!isProjectMember(project, developer)) {
            throw new AccessDeniedException(
                    "Developer is not a member of this project"
            );
        }
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'DEVELOPER')")
    public ProjectResponseDto getProjectById(String projectId) {

        User currentUser = getCurrentUser();

        Project project = projectRepository.findById(projectId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Project not found"));

        checkProjectAccess(project, currentUser);

        return new ProjectResponseDto(
                project.getId(),
                project.getName(),
                project.getDescription(),
                project.getOwner().getId(),
                project.getOwner().getName()
        );
    }

    public void checkProjectManagementAccess(Project project, User user) {

        // Admin can manage members of every project
        if (user.getRole() == UserRole.ADMIN) {
            return;
        }

        // Manager can manage members only in their own projects
        if (user.getRole() == UserRole.MANAGER
                && project.getOwner().getId().equals(user.getId())) {
            return;
        }

        throw new AccessDeniedException(
                "You don't have permission to manage project members"
        );
    }
}
