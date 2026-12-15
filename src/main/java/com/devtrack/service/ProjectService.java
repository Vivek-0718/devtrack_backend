package com.devtrack.service;

import com.devtrack.dto.ProjectDeleteResponseDto;
import com.devtrack.dto.ProjectRequestDto;
import com.devtrack.dto.ProjectResponseDto;
import com.devtrack.dto.ProjectUpdateRequestDto;
import com.devtrack.entity.Project;
import com.devtrack.entity.ProjectMember;
import com.devtrack.entity.User;
import com.devtrack.enums.UserRole;
import com.devtrack.exception.AccessDeniedException;
import com.devtrack.exception.DateMismatchException;
import com.devtrack.exception.ResourceNotFoundException;
import com.devtrack.mapper.ProjectMapper;
import com.devtrack.repository.ProjectMemberRepository;
import com.devtrack.repository.ProjectRepository;
import com.devtrack.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
public class ProjectService {
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final ProjectMapper projectMapper;

    public ProjectService(ProjectRepository projectRepository, UserRepository userRepository, ProjectMemberRepository projectMemberRepository, ProjectMapper projectMapper) {
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.projectMemberRepository = projectMemberRepository;
        this.projectMapper = projectMapper;
    }

    public User getCurrentUser() {
        String email = SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getName();
        return userRepository.findByEmail(email);
    }

    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ProjectResponseDto createProject(ProjectRequestDto request) {
        validateDateRange(
                request.getStartDate(),
                request.getEndDate()
        );
        User currentUser = getCurrentUser();
        Project savedProject = projectRepository.save(projectMapper.toEntity(request, currentUser));

        return projectMapper.toResponse(savedProject);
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

        return projectMapper.toResponse(project);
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

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ProjectResponseDto updateProjectById(String projectId, ProjectUpdateRequestDto projectUpdateRequestDto) {
        validateDateRange(
                projectUpdateRequestDto.getStartDate(),
                projectUpdateRequestDto.getEndDate()
        );
        User currentUser = getCurrentUser();
        Project project = projectRepository.findById(projectId).orElseThrow(() ->
                new ResourceNotFoundException("Project not found")
        );
        checkProjectAccess(project, currentUser);

        project.setName(projectUpdateRequestDto.getName());
        project.setDescription(projectUpdateRequestDto.getDescription());
        project.setStartDate(projectUpdateRequestDto.getStartDate());
        project.setEndDate(projectUpdateRequestDto.getEndDate());
        project.setProjectStatus(projectUpdateRequestDto.getProjectStatus());

        return projectMapper.toResponse(project);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ProjectDeleteResponseDto deleteProjectById(String projectId) {
        User currentUser = getCurrentUser();
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Project not found"));
        checkProjectAccess(project, currentUser);
        projectRepository.deleteById(projectId);
        return new ProjectDeleteResponseDto(projectMapper.toResponse(project), true);
    }

    public List<ProjectResponseDto> getAllProjects() {

        User currentUser = getCurrentUser();

        List<Project> projects;

        if (currentUser.getRole() == UserRole.ADMIN) {
            projects = projectRepository.findAll();

        } else if (currentUser.getRole() == UserRole.MANAGER) {
            projects = projectRepository.findByOwner_Id(
                    currentUser.getId()
            );

        } else if (currentUser.getRole() == UserRole.DEVELOPER) {

            projects = projectMemberRepository
                    .findByUser_Id(currentUser.getId())
                    .stream()
                    .map(ProjectMember::getProject)
                    .toList();

        } else {
            throw new AccessDeniedException(
                    "You are not authorized to view projects"
            );
        }

        return projects.stream()
                .map(projectMapper::toResponse)
                .toList();
    }

    private void validateDateRange(
            LocalDate startDate,
            LocalDate endDate) {

        if (startDate != null
                && endDate != null
                && endDate.isBefore(startDate)) {

            throw new DateMismatchException(
                    "End date cannot be before start date");
        }
    }
}
