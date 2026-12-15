package com.devtrack.mapper;

import com.devtrack.dto.ProjectRequestDto;
import com.devtrack.dto.ProjectResponseDto;
import com.devtrack.entity.Project;
import com.devtrack.entity.User;
import com.devtrack.enums.ProjectStatus;
import org.springframework.stereotype.Component;

@Component
public class ProjectMapper {

    public Project toEntity(ProjectRequestDto requestDto, User currentUser) {
        Project newProject = new Project();
        newProject.setName(requestDto.getName());
        newProject.setDescription(requestDto.getDescription());
        newProject.setStartDate(requestDto.getStartDate());
        newProject.setEndDate(requestDto.getEndDate());
        newProject.setOwner(currentUser);
        newProject.setProjectStatus(ProjectStatus.ACTIVE);
        return newProject;
    }

    public ProjectResponseDto toResponse(Project project) {
        ProjectResponseDto responseDto = new ProjectResponseDto();
        responseDto.setId(project.getId());
        responseDto.setName(project.getName());
        responseDto.setDescription(project.getDescription());
        responseDto.setCreatedAt(project.getCreatedAt());
        responseDto.setOwnerId(project.getOwner().getId());
        responseDto.setOwnerName(project.getOwner().getName());
        responseDto.setStartDate(project.getStartDate());
        responseDto.setEndDate(project.getEndDate());
        responseDto.setProjectStatus(project.getProjectStatus());
        return responseDto;
    }
}
