package com.devtrack.repository;

import com.devtrack.entity.Task;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface TaskRepository extends JpaRepository<Task, String>, JpaSpecificationExecutor<Task> {
    List<Task> findByProject_Id(String projectId);

    List<Task> findByProject_Owner_Id(String ownerId);

    List<Task> findByAssignedUser_Id(String userId);

    Optional<Task> findByIdAndProject_Owner_Id(
            String taskId,
            String ownerId
    );

    Optional<Task> findByIdAndAssignedUser_Id(
            String taskId,
            String userId
    );
}
