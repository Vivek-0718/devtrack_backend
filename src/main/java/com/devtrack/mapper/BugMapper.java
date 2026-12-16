package com.devtrack.mapper;
import com.devtrack.dto.BugRequestDto;
import com.devtrack.dto.BugResponseDto;
import com.devtrack.entity.Bug;
import com.devtrack.entity.Project;
import com.devtrack.entity.User;
import com.devtrack.enums.BugStatus;
import org.springframework.stereotype.Component;

@Component
public class BugMapper {
    public Bug toEntity(BugRequestDto request, Project project, User reporter) {
        Bug bug = new Bug();
        bug.setTitle(request.getTitle().trim());
        bug.setDescription(request.getDescription().trim());
        bug.setSeverity(request.getSeverity());
        bug.setStatus(BugStatus.OPEN);
        bug.setProject(project);
        bug.setReportedBy(reporter);
        return bug;
    }
    public BugResponseDto toResponse(Bug bug) {
        BugResponseDto dto = new BugResponseDto();
        dto.setId(bug.getId()); dto.setTitle(bug.getTitle());
        dto.setDescription(bug.getDescription()); dto.setSeverity(bug.getSeverity());
        dto.setStatus(bug.getStatus()); dto.setProjectId(bug.getProject().getId());
        dto.setProjectName(bug.getProject().getName());
        dto.setReportedById(bug.getReportedBy().getId());
        dto.setReportedByName(bug.getReportedBy().getName());
        dto.setCreatedAt(bug.getCreatedAt()); dto.setUpdatedAt(bug.getUpdatedAt());
        if (bug.getAssignedTo() != null) {
            dto.setAssignedToId(bug.getAssignedTo().getId());
            dto.setAssignedToName(bug.getAssignedTo().getName());
        }
        return dto;
    }
}
