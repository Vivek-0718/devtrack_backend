package com.devtrack.repository;

import com.devtrack.entity.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface CommentRepository extends JpaRepository<Comment, String> {
    List<Comment> findByTask_IdOrderByCreatedAtAsc(String taskId);
}
