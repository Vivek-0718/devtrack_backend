package com.devtrack.service;

import com.devtrack.entity.User;
import com.devtrack.enums.TaskPriority;
import com.devtrack.enums.TaskStatus;
import com.devtrack.enums.UserRole;
import com.devtrack.repository.ProjectRepository;
import com.devtrack.repository.TaskRepository;
import com.devtrack.repository.UserRepository;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import com.devtrack.entity.Task;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskSearchServiceTest {

    @Mock private TaskRepository taskRepository;
    @Mock private ProjectRepository projectRepository;
    @Mock private UserRepository userRepository;
    @Mock private ProjectService projectService;
    @InjectMocks private TaskService taskService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    private User authenticate(String id, String email, UserRole role) {
        User user = new User();
        user.setId(id);
        user.setEmail(email);
        user.setName(role.name());
        user.setRole(role);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(email, "credentials"));
        when(userRepository.findByEmail(email)).thenReturn(user);
        return user;
    }

    @Test
    void emptyResultsPreserveRequestedPageMetadata() {
        authenticate("admin-1", "admin@example.com", UserRole.ADMIN);
        Pageable requested = PageRequest.of(2, 5);

        when(taskRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(Page.empty(requested));

        Page<?> result = taskService.searchTasks(
                null, null, null, null, null, 2, 5, "createdAt", "DESC");

        assertTrue(result.isEmpty());
        assertEquals(2, result.getNumber());
        assertEquals(5, result.getSize());
        assertEquals(0, result.getTotalElements());
        assertEquals(0, result.getTotalPages());
    }

    @Test
    void managerSearchAddsOwnedProjectRestriction() {
        authenticate("manager-1", "manager@example.com", UserRole.MANAGER);
        ArgumentCaptor<Specification<Task>> captor = ArgumentCaptor.forClass(Specification.class);
        when(taskRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(Page.empty(PageRequest.of(0, 10)));

        taskService.searchTasks(null, null, null, null, null,
                0, 10, "createdAt", "DESC");

        verify(taskRepository).findAll(captor.capture(), any(Pageable.class));
        assertSpecificationComparesAgainst(captor.getValue(), "manager-1");
    }

    @Test
    void developerSearchAddsAssignedTaskRestriction() {
        authenticate("developer-1", "developer@example.com", UserRole.DEVELOPER);
        ArgumentCaptor<Specification<Task>> captor = ArgumentCaptor.forClass(Specification.class);
        when(taskRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(Page.empty(PageRequest.of(0, 10)));

        taskService.searchTasks(null, null, null, null, null,
                0, 10, "createdAt", "DESC");

        verify(taskRepository).findAll(captor.capture(), any(Pageable.class));
        assertSpecificationComparesAgainst(captor.getValue(), "developer-1");
    }

    @Test
    void rejectsInvalidSortDirection() {
        authenticate("admin-1", "admin@example.com", UserRole.ADMIN);

        assertThrows(ResponseStatusException.class, () ->
                taskService.searchTasks(null, null, null, null, null,
                        0, 10, "createdAt", "SIDEWAYS"));

        verify(taskRepository, never()).findAll(any(Specification.class), any(Pageable.class));
    }

    @Test
    void rejectsNegativePage() {
        authenticate("admin-1", "admin@example.com", UserRole.ADMIN);

        assertThrows(ResponseStatusException.class, () ->
                taskService.searchTasks(null, null, null, null, null,
                        -1, 10, "createdAt", "DESC"));

        verify(taskRepository, never()).findAll(any(Specification.class), any(Pageable.class));
    }

    private void assertSpecificationComparesAgainst(
            Specification<Task> specification,
            String expectedUserId) {
        @SuppressWarnings("unchecked")
        Root<Task> root = mock(Root.class, RETURNS_DEEP_STUBS);
        CriteriaQuery<?> query = mock(CriteriaQuery.class);
        CriteriaBuilder builder = mock(CriteriaBuilder.class);
        Predicate predicate = mock(Predicate.class);

        when(builder.equal(any(Expression.class), any(Object.class))).thenReturn(predicate);
        when(builder.and(any(Predicate.class), any(Predicate.class))).thenReturn(predicate);

        assertNotNull(specification.toPredicate(root, query, builder));
        verify(builder).equal(any(Expression.class), eq(expectedUserId));
    }
}
