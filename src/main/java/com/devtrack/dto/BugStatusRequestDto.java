package com.devtrack.dto;
import com.devtrack.enums.BugStatus;
import jakarta.validation.constraints.NotNull;
public class BugStatusRequestDto {
    @NotNull private BugStatus status;
    public BugStatusRequestDto() {}
    public BugStatusRequestDto(BugStatus status) { this.status = status; }
    public BugStatus getStatus() { return status; }
    public void setStatus(BugStatus status) { this.status = status; }
}
