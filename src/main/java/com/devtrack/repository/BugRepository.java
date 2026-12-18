package com.devtrack.repository;

import com.devtrack.entity.Bug;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BugRepository extends JpaRepository<Bug, String> {
    List<Bug> findByProject_IdOrderByCreatedAtDesc(String projectId);
    List<Bug> findAllByOrderByCreatedAtDesc();
    List<Bug> findByProject_Owner_IdOrderByCreatedAtDesc(String ownerId);
    List<Bug> findByProject_IdInOrderByCreatedAtDesc(List<String> projectIds);
}
