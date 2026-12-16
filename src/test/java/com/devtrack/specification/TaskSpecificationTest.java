package com.devtrack.specification;

import com.devtrack.entity.Task;
import com.devtrack.enums.TaskPriority;
import com.devtrack.enums.TaskStatus;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class TaskSpecificationTest {

    @SuppressWarnings("unchecked")
    private Root<Task> root() {
        return mock(Root.class, RETURNS_DEEP_STUBS);
    }

    @Test
    void combinesProjectAndStatusFilters() {
        Root<Task> root = root();
        CriteriaQuery<?> query = mock(CriteriaQuery.class);
        CriteriaBuilder builder = mock(CriteriaBuilder.class);
        Predicate projectPredicate = mock(Predicate.class);
        Predicate statusPredicate = mock(Predicate.class);
        Predicate combinedPredicate = mock(Predicate.class);

        when(builder.equal(any(Expression.class), any(Object.class))).thenReturn(projectPredicate, statusPredicate);
        when(builder.and(projectPredicate, statusPredicate)).thenReturn(combinedPredicate);

        Specification<Task> specification = Specification
                .where(TaskSpecification.hasProjectId("project-1"))
                .and(TaskSpecification.hasStatus(TaskStatus.IN_PROGRESS));

        assertSame(combinedPredicate, specification.toPredicate(root, query, builder));
        verify(builder, times(2)).equal(any(Expression.class), any(Object.class));
        verify(builder).and(projectPredicate, statusPredicate);
    }

    @Test
    void combinesPriorityAndAssigneeFilters() {
        Root<Task> root = root();
        CriteriaQuery<?> query = mock(CriteriaQuery.class);
        CriteriaBuilder builder = mock(CriteriaBuilder.class);
        Predicate priorityPredicate = mock(Predicate.class);
        Predicate assigneePredicate = mock(Predicate.class);
        Predicate combinedPredicate = mock(Predicate.class);

        when(builder.equal(any(Expression.class), any(Object.class))).thenReturn(priorityPredicate, assigneePredicate);
        when(builder.and(priorityPredicate, assigneePredicate)).thenReturn(combinedPredicate);

        Specification<Task> specification = Specification
                .where(TaskSpecification.hasPriority(TaskPriority.HIGH))
                .and(TaskSpecification.hasAssigneeId("developer-1"));

        assertSame(combinedPredicate, specification.toPredicate(root, query, builder));
        verify(builder, times(2)).equal(any(Expression.class), any(Object.class));
        verify(builder).and(priorityPredicate, assigneePredicate);
    }

    @Test
    @SuppressWarnings("unchecked")
    void searchesTitleWithoutCaseSensitivity() {
        Root<Task> root = root();
        CriteriaQuery<?> query = mock(CriteriaQuery.class);
        CriteriaBuilder builder = mock(CriteriaBuilder.class);
        Expression<String> titleExpression = mock(Expression.class);
        Expression<String> lowerExpression = mock(Expression.class);
        Predicate expected = mock(Predicate.class);

        when(root.get("title")).thenReturn((jakarta.persistence.criteria.Path) titleExpression);
        when(builder.lower(titleExpression)).thenReturn(lowerExpression);
        when(builder.like(lowerExpression, "%implement jwt%")).thenReturn(expected);

        Predicate actual = TaskSpecification.titleContains("  ImPlEmEnT JWT  ")
                .toPredicate(root, query, builder);

        assertSame(expected, actual);
        verify(builder).lower(titleExpression);
        verify(builder).like(lowerExpression, "%implement jwt%");
    }

    @Test
    void nullAndBlankFiltersDoNotRestrictResults() {
        Root<Task> root = root();
        CriteriaQuery<?> query = mock(CriteriaQuery.class);
        CriteriaBuilder builder = mock(CriteriaBuilder.class);
        Predicate unrestricted = mock(Predicate.class);
        when(builder.conjunction()).thenReturn(unrestricted);

        assertSame(unrestricted, TaskSpecification.hasProjectId(null).toPredicate(root, query, builder));
        assertSame(unrestricted, TaskSpecification.hasProjectId("  ").toPredicate(root, query, builder));
        assertSame(unrestricted, TaskSpecification.hasStatus(null).toPredicate(root, query, builder));
        assertSame(unrestricted, TaskSpecification.hasPriority(null).toPredicate(root, query, builder));
        assertSame(unrestricted, TaskSpecification.hasAssigneeId(" ").toPredicate(root, query, builder));
        assertSame(unrestricted, TaskSpecification.titleContains("\t ").toPredicate(root, query, builder));

        verify(builder, times(6)).conjunction();
        verifyNoMoreInteractions(builder);
    }
}
