package com.devtrack.dto;
import jakarta.validation.constraints.NotBlank;
public class BugAssignmentRequestDto {
    @NotBlank private String assignedToUserId;
    public BugAssignmentRequestDto() {}
    public BugAssignmentRequestDto(String assignedToUserId) { this.assignedToUserId = assignedToUserId; }
    public String getAssignedToUserId() { return assignedToUserId; }
    public void setAssignedToUserId(String assignedToUserId) { this.assignedToUserId = assignedToUserId; }
}
