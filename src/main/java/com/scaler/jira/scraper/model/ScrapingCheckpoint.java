package com.scaler.jira.scraper.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * Represents the current state of scraping operation to enable resumable execution.
 * This checkpoint is saved periodically to allow recovery from interruptions.
 */
public class ScrapingCheckpoint {
    
    @JsonProperty("session_id")
    private String sessionId;
    
    @JsonProperty("started_at")
    private LocalDateTime startedAt;
    
    @JsonProperty("last_updated")
    private LocalDateTime lastUpdated;
    
    @JsonProperty("total_projects")
    private int totalProjects;
    
    @JsonProperty("completed_projects")
    private int completedProjects;
    
    @JsonProperty("current_project")
    private String currentProject;
    
    @JsonProperty("project_progress")
    private Map<String, ProjectProgress> projectProgress;
    
    @JsonProperty("total_issues_processed")
    private long totalIssuesProcessed;
    
    @JsonProperty("total_issues_transformed")
    private long totalIssuesTransformed;
    
    @JsonProperty("errors_encountered")
    private int errorsEncountered;
    
    @JsonProperty("status")
    private ScrapingStatus status;
    
    @JsonProperty("configuration_hash")
    private String configurationHash;  // To detect config changes
    
    @JsonProperty("output_files")
    private Map<String, String> outputFiles;  // Track output file locations
    
    // Constructors
    public ScrapingCheckpoint() {
        this.sessionId = generateSessionId();
        this.startedAt = LocalDateTime.now();
        this.lastUpdated = LocalDateTime.now();
        this.projectProgress = new HashMap<>();
        this.outputFiles = new HashMap<>();
        this.status = ScrapingStatus.INITIALIZED;
    }
    
    public ScrapingCheckpoint(String sessionId) {
        this();
        this.sessionId = sessionId;
    }
    
    // Getters and setters
    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }
    
    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }
    
    public LocalDateTime getLastUpdated() { return lastUpdated; }
    public void setLastUpdated(LocalDateTime lastUpdated) { this.lastUpdated = lastUpdated; }
    
    public int getTotalProjects() { return totalProjects; }
    public void setTotalProjects(int totalProjects) { this.totalProjects = totalProjects; }
    
    public int getCompletedProjects() { return completedProjects; }
    public void setCompletedProjects(int completedProjects) { this.completedProjects = completedProjects; }
    
    public String getCurrentProject() { return currentProject; }
    public void setCurrentProject(String currentProject) { this.currentProject = currentProject; }
    
    public Map<String, ProjectProgress> getProjectProgress() { return projectProgress; }
    public void setProjectProgress(Map<String, ProjectProgress> projectProgress) { this.projectProgress = projectProgress; }
    
    public long getTotalIssuesProcessed() { return totalIssuesProcessed; }
    public void setTotalIssuesProcessed(long totalIssuesProcessed) { this.totalIssuesProcessed = totalIssuesProcessed; }
    
    public long getTotalIssuesTransformed() { return totalIssuesTransformed; }
    public void setTotalIssuesTransformed(long totalIssuesTransformed) { this.totalIssuesTransformed = totalIssuesTransformed; }
    
    public int getErrorsEncountered() { return errorsEncountered; }
    public void setErrorsEncountered(int errorsEncountered) { this.errorsEncountered = errorsEncountered; }
    
    public ScrapingStatus getStatus() { return status; }
    public void setStatus(ScrapingStatus status) { 
        this.status = status; 
        this.lastUpdated = LocalDateTime.now();
    }
    
    public String getConfigurationHash() { return configurationHash; }
    public void setConfigurationHash(String configurationHash) { this.configurationHash = configurationHash; }
    
    public Map<String, String> getOutputFiles() { return outputFiles; }
    public void setOutputFiles(Map<String, String> outputFiles) { this.outputFiles = outputFiles; }
    
    /**
     * Progress information for a specific project
     */
    public static class ProjectProgress {
        @JsonProperty("project_key")
        private String projectKey;
        
        @JsonProperty("total_issues")
        private int totalIssues;
        
        @JsonProperty("processed_issues")
        private int processedIssues;
        
        @JsonProperty("last_processed_issue")
        private String lastProcessedIssue;
        
        @JsonProperty("last_start_at")
        private int lastStartAt;  // For pagination
        
        @JsonProperty("status")
        private ProjectStatus status;
        
        @JsonProperty("started_at")
        private LocalDateTime startedAt;
        
        @JsonProperty("completed_at")
        private LocalDateTime completedAt;
        
        @JsonProperty("errors")
        private int errors;
        
        // Constructors
        public ProjectProgress() {}
        
        public ProjectProgress(String projectKey) {
            this.projectKey = projectKey;
            this.startedAt = LocalDateTime.now();
            this.status = ProjectStatus.STARTED;
        }
        
        // Getters and setters
        public String getProjectKey() { return projectKey; }
        public void setProjectKey(String projectKey) { this.projectKey = projectKey; }
        
        public int getTotalIssues() { return totalIssues; }
        public void setTotalIssues(int totalIssues) { this.totalIssues = totalIssues; }
        
        public int getProcessedIssues() { return processedIssues; }
        public void setProcessedIssues(int processedIssues) { this.processedIssues = processedIssues; }
        
        public String getLastProcessedIssue() { return lastProcessedIssue; }
        public void setLastProcessedIssue(String lastProcessedIssue) { this.lastProcessedIssue = lastProcessedIssue; }
        
        public int getLastStartAt() { return lastStartAt; }
        public void setLastStartAt(int lastStartAt) { this.lastStartAt = lastStartAt; }
        
        public ProjectStatus getStatus() { return status; }
        public void setStatus(ProjectStatus status) { this.status = status; }
        
        public LocalDateTime getStartedAt() { return startedAt; }
        public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }
        
        public LocalDateTime getCompletedAt() { return completedAt; }
        public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }
        
        public int getErrors() { return errors; }
        public void setErrors(int errors) { this.errors = errors; }
        
        /**
         * Calculate progress percentage for this project
         * @return progress percentage (0-100)
         */
        public double getProgressPercentage() {
            if (totalIssues == 0) return 0.0;
            return (double) processedIssues / totalIssues * 100.0;
        }
        
        /**
         * Check if this project is completed
         * @return true if all issues processed
         */
        public boolean isCompleted() {
            return status == ProjectStatus.COMPLETED || 
                   (totalIssues > 0 && processedIssues >= totalIssues);
        }
    }
    
    /**
     * Overall scraping status
     */
    public enum ScrapingStatus {
        INITIALIZED("Scraping session initialized"),
        IN_PROGRESS("Scraping in progress"),
        PAUSED("Scraping paused"),
        COMPLETED("Scraping completed successfully"),
        FAILED("Scraping failed with errors"),
        CANCELLED("Scraping cancelled by user");
        
        private final String description;
        
        ScrapingStatus(String description) {
            this.description = description;
        }
        
        public String getDescription() { return description; }
    }
    
    /**
     * Project-specific status
     */
    public enum ProjectStatus {
        PENDING("Project pending processing"),
        STARTED("Project processing started"),
        IN_PROGRESS("Project processing in progress"),
        COMPLETED("Project processing completed"),
        FAILED("Project processing failed"),
        SKIPPED("Project processing skipped");
        
        private final String description;
        
        ProjectStatus(String description) {
            this.description = description;
        }
        
        public String getDescription() { return description; }
    }
    
    // Utility methods
    
    /**
     * Update the checkpoint with processed issue information
     * @param projectKey The project being processed
     * @param issueKey The issue that was processed
     * @param startAt Current pagination position
     */
    public void updateProgress(String projectKey, String issueKey, int startAt) {
        ProjectProgress progress = projectProgress.computeIfAbsent(projectKey, ProjectProgress::new);
        progress.setProcessedIssues(progress.getProcessedIssues() + 1);
        progress.setLastProcessedIssue(issueKey);
        progress.setLastStartAt(startAt);
        
        this.totalIssuesProcessed++;
        this.lastUpdated = LocalDateTime.now();
    }
    
    /**
     * Mark a project as completed
     * @param projectKey The project that was completed
     */
    public void completeProject(String projectKey) {
        ProjectProgress progress = projectProgress.get(projectKey);
        if (progress != null) {
            progress.setStatus(ProjectStatus.COMPLETED);
            progress.setCompletedAt(LocalDateTime.now());
        }
        this.completedProjects++;
        this.lastUpdated = LocalDateTime.now();
    }
    
    /**
     * Increment error count for a project
     * @param projectKey The project where error occurred
     */
    public void incrementError(String projectKey) {
        ProjectProgress progress = projectProgress.get(projectKey);
        if (progress != null) {
            progress.setErrors(progress.getErrors() + 1);
        }
        this.errorsEncountered++;
        this.lastUpdated = LocalDateTime.now();
    }
    
    /**
     * Calculate overall progress percentage
     * @return progress percentage (0-100)
     */
    public double getOverallProgressPercentage() {
        if (totalProjects == 0) return 0.0;
        double projectWeight = 100.0 / totalProjects;
        double totalProgress = 0.0;
        
        for (ProjectProgress progress : projectProgress.values()) {
            totalProgress += progress.getProgressPercentage() * projectWeight / 100.0;
        }
        
        return totalProgress;
    }
    
    /**
     * Generate a unique session ID
     * @return unique session ID
     */
    private String generateSessionId() {
        return "scraping_" + System.currentTimeMillis() + "_" + 
               Integer.toHexString((int)(Math.random() * 65536));
    }
    
    @Override
    public String toString() {
        return "ScrapingCheckpoint{" +
                "sessionId='" + sessionId + '\'' +
                ", status=" + status +
                ", totalProjects=" + totalProjects +
                ", completedProjects=" + completedProjects +
                ", currentProject='" + currentProject + '\'' +
                ", totalIssuesProcessed=" + totalIssuesProcessed +
                ", progressPercentage=" + String.format("%.1f", getOverallProgressPercentage()) + "%" +
                '}';
    }
}
