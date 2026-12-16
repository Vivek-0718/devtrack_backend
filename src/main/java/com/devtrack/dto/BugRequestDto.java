package com.devtrack.dto;
import com.devtrack.enums.BugSeverity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class BugRequestDto {
    @NotBlank @Size(max = 200)
    private String title;
    @NotBlank @Size(max = 4000)
    private String description;
    @NotNull
    private BugSeverity severity;
    public BugRequestDto() {}
    public BugRequestDto(String title, String description, BugSeverity severity) {
        this.title = title; this.description = description; this.severity = severity;
    }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BugSeverity getSeverity() { return severity; }
    public void setSeverity(BugSeverity severity) { this.severity = severity; }
}
