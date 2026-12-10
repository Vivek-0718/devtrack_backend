package com.devtrack.service;

import com.devtrack.entity.Project;
import com.devtrack.entity.ProjectMember;
import com.devtrack.entity.User;
import com.devtrack.enums.UserRole;
import com.devtrack.exception.ResourceNotFoundException;
import com.devtrack.repository.ProjectMemberRepository;
import com.devtrack.repository.ProjectRepository;
import com.devtrack.repository.UserRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class ProjectMemberService {

    private final ProjectMemberRepository projectMemberRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final ProjectService projectService;

    public ProjectMemberService(ProjectMemberRepository projectMemberRepository, ProjectRepository projectRepository, UserRepository userRepository, ProjectService projectService) {
        this.projectMemberRepository = projectMemberRepository;
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.projectService = projectService;
    }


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
}
