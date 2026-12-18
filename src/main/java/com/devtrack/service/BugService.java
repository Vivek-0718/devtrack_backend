package com.devtrack.service;

import com.devtrack.dto.BugRequestDto;
import com.devtrack.dto.BugResponseDto;
import com.devtrack.entity.Bug;
import com.devtrack.entity.Project;
import com.devtrack.entity.ProjectMember;
import com.devtrack.entity.User;
import com.devtrack.enums.BugStatus;
import com.devtrack.enums.UserRole;
import com.devtrack.exception.AccessDeniedException;
import com.devtrack.exception.ResourceNotFoundException;
import com.devtrack.mapper.BugMapper;
import com.devtrack.repository.BugRepository;
import com.devtrack.repository.ProjectMemberRepository;
import com.devtrack.repository.ProjectRepository;
import com.devtrack.repository.UserRepository;
import jakarta.transaction.Transactional;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class BugService {
    private final BugRepository bugRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final ProjectService projectService;
    private final BugMapper bugMapper;
    private final ProjectMemberRepository projectMemberRepository;

    public BugService(
            BugRepository bugRepository,
            ProjectRepository projectRepository,
            UserRepository userRepository,
            ProjectService projectService,
            BugMapper bugMapper,
            ProjectMemberRepository projectMemberRepository) {
        this.bugRepository = bugRepository;
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.projectService = projectService;
        this.bugMapper = bugMapper;
        this.projectMemberRepository = projectMemberRepository;
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'DEVELOPER')")
    public BugResponseDto reportBug(String projectId, BugRequestDto request) {
        User reporter = projectService.getCurrentUser();
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
        projectService.checkProjectAccess(project, reporter);
        return bugMapper.toResponse(bugRepository.save(bugMapper.toEntity(request, project, reporter)));
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'DEVELOPER')")
    public List<BugResponseDto> listAccessibleBugs() {
        User currentUser = projectService.getCurrentUser();
        List<Bug> bugs = switch (currentUser.getRole()) {
            case ADMIN -> bugRepository.findAllByOrderByCreatedAtDesc();
            case MANAGER -> bugRepository.findByProject_Owner_IdOrderByCreatedAtDesc(currentUser.getId());
            case DEVELOPER -> {
                List<String> projectIds = projectMemberRepository.findByUser_Id(currentUser.getId())
                        .stream()
                        .map(ProjectMember::getProject)
                        .map(Project::getId)
                        .toList();
                yield projectIds.isEmpty()
                        ? List.of()
                        : bugRepository.findByProject_IdInOrderByCreatedAtDesc(projectIds);
            }
        };
        return bugs.stream().map(bugMapper::toResponse).toList();
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'DEVELOPER')")
    public List<BugResponseDto> listProjectBugs(String projectId) {
        User currentUser = projectService.getCurrentUser();
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ResourceNotFoundException("Project not found"));
        projectService.checkProjectAccess(project, currentUser);
        return bugRepository.findByProject_IdOrderByCreatedAtDesc(projectId)
                .stream().map(bugMapper::toResponse).toList();
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'DEVELOPER')")
    public BugResponseDto getBug(String bugId) {
        User currentUser = projectService.getCurrentUser();
        Bug bug = findBug(bugId);
        projectService.checkProjectAccess(bug.getProject(), currentUser);
        return bugMapper.toResponse(bug);
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public BugResponseDto assignBug(String bugId, String developerId) {
        User currentUser = projectService.getCurrentUser();
        Bug bug = findBug(bugId);
        projectService.checkProjectManagementAccess(bug.getProject(), currentUser);
        User developer = userRepository.findById(developerId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        projectService.checkDeveloperMembership(bug.getProject(), developer);
        bug.setAssignedTo(developer);
        bug.setUpdatedAt(LocalDateTime.now());
        return bugMapper.toResponse(bugRepository.save(bug));
    }

    @Transactional
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'DEVELOPER')")
    public BugResponseDto updateBugStatus(String bugId, BugStatus newStatus) {
        User currentUser = projectService.getCurrentUser();
        Bug bug = findBug(bugId);
        projectService.checkProjectAccess(bug.getProject(), currentUser);
        if (newStatus == null) throw new IllegalArgumentException("Bug status cannot be null");

        if (currentUser.getRole() == UserRole.DEVELOPER) {
            if (bug.getAssignedTo() == null || !bug.getAssignedTo().getId().equals(currentUser.getId())) {
                throw new AccessDeniedException("Only the assigned developer can update this bug");
            }
        } else if (currentUser.getRole() == UserRole.MANAGER &&
                !bug.getProject().getOwner().getId().equals(currentUser.getId())) {
            throw new AccessDeniedException("Only the project owner can update bug status");
        }

        boolean allowed = switch (bug.getStatus()) {
            case OPEN -> newStatus == BugStatus.IN_PROGRESS;
            case IN_PROGRESS -> newStatus == BugStatus.RESOLVED;
            case RESOLVED -> newStatus == BugStatus.CLOSED;
            case CLOSED -> false;
        };
        if (!allowed) {
            throw new IllegalArgumentException(
                    "Invalid bug status transition: " + bug.getStatus() + " -> " + newStatus);
        }
        bug.setStatus(newStatus);
        bug.setUpdatedAt(LocalDateTime.now());
        return bugMapper.toResponse(bugRepository.save(bug));
    }

    private Bug findBug(String bugId) {
        return bugRepository.findById(bugId)
                .orElseThrow(() -> new ResourceNotFoundException("Bug not found"));
    }
}
