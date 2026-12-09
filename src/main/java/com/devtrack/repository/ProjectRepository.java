package com.devtrack.repository;

import com.devtrack.entity.Project;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProjectRepository extends JpaRepository<Project,String> {
    List<Project> findByOwner_Id(String ownerId);

    boolean existsByIdAndOwner_Id(
            String projectId,
            String ownerId
    );


}
