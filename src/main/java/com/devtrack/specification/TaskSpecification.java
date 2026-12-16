package com.devtrack.specification;

import com.devtrack.entity.Task;
import com.devtrack.enums.TaskPriority;
import com.devtrack.enums.TaskStatus;
import org.springframework.data.jpa.domain.Specification;

public final class TaskSpecification {

    private TaskSpecification() {
    }

    public static Specification<Task> hasProjectId(String projectId) {
        return (root, query, criteriaBuilder) ->
                projectId == null || projectId.isBlank()
                        ? criteriaBuilder.conjunction()
                        : criteriaBuilder.equal(root.get("project").get("id"), projectId);
    }

    public static Specification<Task> hasStatus(TaskStatus status) {
        return (root, query, criteriaBuilder) ->
                status == null
                        ? criteriaBuilder.conjunction()
                        : criteriaBuilder.equal(root.get("status"), status);
    }

    public static Specification<Task> hasPriority(TaskPriority priority) {
        return (root, query, criteriaBuilder) ->
                priority == null
                        ? criteriaBuilder.conjunction()
                        : criteriaBuilder.equal(root.get("priority"), priority);
    }

    public static Specification<Task> hasAssigneeId(String assigneeId) {
        return (root, query, criteriaBuilder) ->
                assigneeId == null || assigneeId.isBlank()
                        ? criteriaBuilder.conjunction()
                        : criteriaBuilder.equal(root.get("assignedUser").get("id"), assigneeId);
    }

    public static Specification<Task> titleContains(String title) {
        return (root, query, criteriaBuilder) -> {
            if (title == null || title.isBlank()) {
                return criteriaBuilder.conjunction();
            }

            String searchTerm = "%" + title.trim().toLowerCase() + "%";
            return criteriaBuilder.like(
                    criteriaBuilder.lower(root.get("title")),
                    searchTerm
            );
        };
    }

    public static Specification<Task> ownedByManager(String managerId) {
        return (root, query, criteriaBuilder) ->
                criteriaBuilder.equal(
                        root.get("project").get("owner").get("id"),
                        managerId
                );
    }

    public static Specification<Task> assignedToDeveloper(String developerId) {
        return (root, query, criteriaBuilder) ->
                criteriaBuilder.equal(
                        root.get("assignedUser").get("id"),
                        developerId
                );
    }
}
