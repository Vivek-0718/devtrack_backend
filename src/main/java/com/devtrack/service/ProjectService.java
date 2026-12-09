package com.devtrack.service;

import com.devtrack.dto.ProjectRequestDto;
import com.devtrack.dto.ProjectResponseDto;
import com.devtrack.entity.Project;
import com.devtrack.entity.User;
import com.devtrack.enums.UserRole;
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

    public ProjectService(ProjectRepository projectRepository, UserRepository userRepository) {
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
    }
    private User getCurrentUser() {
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

        if (user.getRole() == UserRole.ADMIN) {
            return;
        }

        if (user.getRole() == UserRole.MANAGER &&
                project.getOwner().getId().equals(user.getId())) {
            return;
        }

        throw new AccessDeniedException(
                "You don't have permission to access this project"
        );
    }
}
