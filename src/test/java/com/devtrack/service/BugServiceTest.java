package com.devtrack.service;

import com.devtrack.dto.BugRequestDto;
import com.devtrack.dto.BugResponseDto;
import com.devtrack.entity.Bug;
import com.devtrack.entity.Project;
import com.devtrack.entity.ProjectMember;
import com.devtrack.entity.User;
import com.devtrack.enums.BugSeverity;
import com.devtrack.enums.BugStatus;
import com.devtrack.enums.UserRole;
import com.devtrack.exception.AccessDeniedException;
import com.devtrack.exception.ResourceNotFoundException;
import com.devtrack.mapper.BugMapper;
import com.devtrack.repository.BugRepository;
import com.devtrack.repository.ProjectMemberRepository;
import com.devtrack.repository.ProjectRepository;
import com.devtrack.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BugServiceTest {
    @Mock private BugRepository bugRepository;
    @Mock private ProjectRepository projectRepository;
    @Mock private UserRepository userRepository;
    @Mock private ProjectService projectService;
    @Mock private ProjectMemberRepository projectMemberRepository;

    private BugService bugService;
    private User admin;
    private User manager;
    private User developer;
    private Project project;

    @BeforeEach
    void setUp() {
        bugService = new BugService(bugRepository, projectRepository, userRepository,
                projectService, new BugMapper(), projectMemberRepository);
        admin = user("admin-1", "admin@example.com", UserRole.ADMIN);
        manager = user("manager-1", "manager@example.com", UserRole.MANAGER);
        developer = user("developer-1", "developer@example.com", UserRole.DEVELOPER);
        project = new Project();
        project.setId("project-1");
        project.setName("DevTrack");
        project.setOwner(manager);
    }

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private User user(String id, String email, UserRole role) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setName(role.name());
        user.setRole(role);
        return user;
    }

    private void authenticate(User user) {
        when(projectService.getCurrentUser()).thenReturn(user);
    }

    private Bug bug(BugStatus status, User assignee) {
        Bug bug = new Bug();
        bug.setId("bug-1");
        bug.setTitle("Login fails");
        bug.setDescription("Login returns an error");
        bug.setSeverity(BugSeverity.HIGH);
        bug.setStatus(status);
        bug.setProject(project);
        bug.setReportedBy(manager);
        bug.setAssignedTo(assignee);
        bug.setCreatedAt(LocalDateTime.of(2026, 12, 1, 9, 0));
        bug.setUpdatedAt(LocalDateTime.of(2026, 12, 1, 9, 0));
        return bug;
    }

    @Test
    void reportsBugWithAuthenticatedReporterAndOpenStatus() {
        authenticate(developer);
        when(projectRepository.findById("project-1")).thenReturn(Optional.of(project));
        when(bugRepository.save(any(Bug.class))).thenAnswer(invocation -> {
            Bug saved = invocation.getArgument(0);
            saved.setId("bug-1");
            saved.onCreate();
            return saved;
        });

        BugResponseDto response = bugService.reportBug("project-1",
                new BugRequestDto(" Login fails ", " Login returns an error ", BugSeverity.HIGH));

        assertEquals("bug-1", response.getId());
        assertEquals("Login fails", response.getTitle());
        assertEquals("Login returns an error", response.getDescription());
        assertEquals(BugSeverity.HIGH, response.getSeverity());
        assertEquals(BugStatus.OPEN, response.getStatus());
        assertEquals("developer-1", response.getReportedById());
        assertNotNull(response.getCreatedAt());
        verify(projectService).checkProjectAccess(project, developer);
    }

    @Test
    void rejectsReportingAgainstMissingProject() {
        authenticate(manager);
        when(projectRepository.findById("missing")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> bugService.reportBug("missing",
                new BugRequestDto("Title", "Description", BugSeverity.LOW)));
        verify(bugRepository, never()).save(any(Bug.class));
    }

    @Test
    void rejectsReportingWhenProjectAccessIsDenied() {
        authenticate(developer);
        when(projectRepository.findById("project-1")).thenReturn(Optional.of(project));
        doThrow(new AccessDeniedException("Access denied"))
                .when(projectService).checkProjectAccess(project, developer);

        assertThrows(AccessDeniedException.class, () -> bugService.reportBug("project-1",
                new BugRequestDto("Title", "Description", BugSeverity.LOW)));
        verify(bugRepository, never()).save(any(Bug.class));
    }

    @Test
    void listsOnlyBugsFromAnAuthorizedProject() {
        authenticate(manager);
        Bug bug = bug(BugStatus.OPEN, null);
        when(projectRepository.findById("project-1")).thenReturn(Optional.of(project));
        when(bugRepository.findByProject_IdOrderByCreatedAtDesc("project-1")).thenReturn(List.of(bug));

        List<BugResponseDto> response = bugService.listProjectBugs("project-1");

        assertEquals(1, response.size());
        assertEquals("bug-1", response.get(0).getId());
        verify(projectService).checkProjectAccess(project, manager);
    }

    @Test
    void adminCanListBugsAcrossAllProjects() {
        authenticate(admin);
        when(bugRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(bug(BugStatus.OPEN, null)));

        List<BugResponseDto> response = bugService.listAccessibleBugs();

        assertEquals(1, response.size());
        verify(bugRepository).findAllByOrderByCreatedAtDesc();
        verifyNoInteractions(projectMemberRepository);
    }

    @Test
    void managerCanListBugsOnlyFromOwnedProjects() {
        authenticate(manager);
        when(bugRepository.findByProject_Owner_IdOrderByCreatedAtDesc("manager-1"))
                .thenReturn(List.of(bug(BugStatus.OPEN, null)));

        List<BugResponseDto> response = bugService.listAccessibleBugs();

        assertEquals(1, response.size());
        verify(bugRepository).findByProject_Owner_IdOrderByCreatedAtDesc("manager-1");
        verifyNoInteractions(projectMemberRepository);
    }

    @Test
    void developerCanListBugsOnlyFromMemberProjects() {
        authenticate(developer);
        ProjectMember membership = new ProjectMember();
        membership.setProject(project);
        membership.setUser(developer);
        when(projectMemberRepository.findByUser_Id("developer-1")).thenReturn(List.of(membership));
        when(bugRepository.findByProject_IdInOrderByCreatedAtDesc(List.of("project-1")))
                .thenReturn(List.of(bug(BugStatus.OPEN, developer)));

        List<BugResponseDto> response = bugService.listAccessibleBugs();

        assertEquals(1, response.size());
        verify(bugRepository).findByProject_IdInOrderByCreatedAtDesc(List.of("project-1"));
    }

    @Test
    void developerWithNoProjectMembershipGetsEmptyBugList() {
        authenticate(developer);
        when(projectMemberRepository.findByUser_Id("developer-1")).thenReturn(List.of());

        assertTrue(bugService.listAccessibleBugs().isEmpty());
        verifyNoInteractions(bugRepository);
    }

    @Test
    void getsBugWhenCallerCanAccessItsProject() {
        authenticate(manager);
        when(bugRepository.findById("bug-1")).thenReturn(Optional.of(bug(BugStatus.OPEN, null)));

        BugResponseDto response = bugService.getBug("bug-1");

        assertEquals("bug-1", response.getId());
        verify(projectService).checkProjectAccess(project, manager);
    }

    @Test
    void throwsWhenBugDoesNotExist() {
        authenticate(manager);
        when(bugRepository.findById("missing")).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> bugService.getBug("missing"));
    }

    @Test
    void assignsBugToProjectMemberDeveloper() {
        authenticate(manager);
        Bug bug = bug(BugStatus.OPEN, null);
        when(bugRepository.findById("bug-1")).thenReturn(Optional.of(bug));
        when(userRepository.findById("developer-1")).thenReturn(Optional.of(developer));
        when(bugRepository.save(any(Bug.class))).thenAnswer(invocation -> invocation.getArgument(0));

        BugResponseDto response = bugService.assignBug("bug-1", "developer-1");

        assertEquals("developer-1", response.getAssignedToId());
        assertNotNull(response.getUpdatedAt());
        verify(projectService).checkProjectManagementAccess(project, manager);
        verify(projectService).checkDeveloperMembership(project, developer);
    }

    @Test
    void rejectsAssignmentToDeveloperOutsideProject() {
        authenticate(manager);
        Bug bug = bug(BugStatus.OPEN, null);
        when(bugRepository.findById("bug-1")).thenReturn(Optional.of(bug));
        when(userRepository.findById("developer-1")).thenReturn(Optional.of(developer));
        doThrow(new AccessDeniedException("Developer is not a project member"))
                .when(projectService).checkDeveloperMembership(project, developer);

        assertThrows(AccessDeniedException.class, () -> bugService.assignBug("bug-1", "developer-1"));
        verify(bugRepository, never()).save(any(Bug.class));
    }

    @Test
    void assignedDeveloperCanAdvanceBugStatus() {
        authenticate(developer);
        Bug bug = bug(BugStatus.OPEN, developer);
        when(bugRepository.findById("bug-1")).thenReturn(Optional.of(bug));
        when(bugRepository.save(any(Bug.class))).thenAnswer(invocation -> invocation.getArgument(0));

        BugResponseDto response = bugService.updateBugStatus("bug-1", BugStatus.IN_PROGRESS);

        assertEquals(BugStatus.IN_PROGRESS, response.getStatus());
        assertTrue(response.getUpdatedAt().isAfter(LocalDateTime.of(2026, 12, 1, 9, 0))
                || response.getUpdatedAt().isEqual(LocalDateTime.of(2026, 12, 1, 9, 0)));
    }

    @Test
    void rejectsStatusChangeByUnassignedDeveloper() {
        authenticate(developer);
        when(bugRepository.findById("bug-1")).thenReturn(Optional.of(bug(BugStatus.OPEN, null)));

        assertThrows(AccessDeniedException.class,
                () -> bugService.updateBugStatus("bug-1", BugStatus.IN_PROGRESS));
        verify(bugRepository, never()).save(any(Bug.class));
    }

    @Test
    void rejectsInvalidBugStatusTransition() {
        authenticate(manager);
        when(bugRepository.findById("bug-1")).thenReturn(Optional.of(bug(BugStatus.OPEN, developer)));

        assertThrows(IllegalArgumentException.class,
                () -> bugService.updateBugStatus("bug-1", BugStatus.CLOSED));
        verify(bugRepository, never()).save(any(Bug.class));
    }

    @Test
    void allowsOnlySequentialLifecycleTransitions() {
        authenticate(manager);
        Bug bug = bug(BugStatus.OPEN, developer);
        when(bugRepository.findById("bug-1")).thenReturn(Optional.of(bug));
        when(bugRepository.save(any(Bug.class))).thenAnswer(invocation -> invocation.getArgument(0));

        assertEquals(BugStatus.IN_PROGRESS, bugService.updateBugStatus("bug-1", BugStatus.IN_PROGRESS).getStatus());
        assertEquals(BugStatus.RESOLVED, bugService.updateBugStatus("bug-1", BugStatus.RESOLVED).getStatus());
        assertEquals(BugStatus.CLOSED, bugService.updateBugStatus("bug-1", BugStatus.CLOSED).getStatus());
        assertThrows(IllegalArgumentException.class,
                () -> bugService.updateBugStatus("bug-1", BugStatus.OPEN));
    }
}
