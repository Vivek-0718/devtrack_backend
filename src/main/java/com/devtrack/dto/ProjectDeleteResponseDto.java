package com.devtrack.dto;

public class ProjectDeleteResponseDto {
    private boolean isDeleted;
    private ProjectResponseDto projectResponseDto;

    public ProjectDeleteResponseDto(ProjectResponseDto projectResponseDto, boolean isDeleted) {
        this.projectResponseDto = projectResponseDto;
        this.isDeleted = isDeleted;
    }

    public ProjectResponseDto getProjectResponseDto() {
        return projectResponseDto;
    }

    public void setProjectResponseDto(ProjectResponseDto projectResponseDto) {
        this.projectResponseDto = projectResponseDto;
    }

    public boolean isDeleted() {
        return isDeleted;
    }

    public void setDeleted(boolean isDeleted) {
        this.isDeleted = isDeleted;
    }
}
