package com.scaler.jira.scraper.model;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * Represents a transformed Jira issue optimized for LLM training.
 * This contains structured data that can be used for various ML tasks
 * like summarization, classification, and QnA.
 */
public class LLMTrainingData {
    
    // Basic identification
    @JsonProperty("issue_id")
    private String issueId;
    
    @JsonProperty("issue_key")
    private String issueKey;
    
    @JsonProperty("project_key")
    private String projectKey;
    
    @JsonProperty("project_name")
    private String projectName;
    
    // Content for training
    @JsonProperty("title")
    private String title;
    
    @JsonProperty("description")
    private String description;
    
    @JsonProperty("comments")
    private List<String> comments;
    
    @JsonProperty("full_text")
    private String fullText;  // Combined title + description + comments
    
    // Metadata for context
    @JsonProperty("metadata")
    private IssueMetadata metadata;
    
    // Derived training tasks
    @JsonProperty("training_tasks")
    private List<TrainingTask> trainingTasks;
    
    // Timestamps
    @JsonProperty("created_at")
    private LocalDateTime createdAt;
    
    @JsonProperty("processed_at")
    private LocalDateTime processedAt;
    
    // Constructors
    public LLMTrainingData() {
        this.processedAt = LocalDateTime.now();
    }
    
    // Getters and setters
    public String getIssueId() { return issueId; }
    public void setIssueId(String issueId) { this.issueId = issueId; }
    
    public String getIssueKey() { return issueKey; }
    public void setIssueKey(String issueKey) { this.issueKey = issueKey; }
    
    public String getProjectKey() { return projectKey; }
    public void setProjectKey(String projectKey) { this.projectKey = projectKey; }
    
    public String getProjectName() { return projectName; }
    public void setProjectName(String projectName) { this.projectName = projectName; }
    
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    
    public List<String> getComments() { return comments; }
    public void setComments(List<String> comments) { this.comments = comments; }
    
    public String getFullText() { return fullText; }
    public void setFullText(String fullText) { this.fullText = fullText; }
    
    public IssueMetadata getMetadata() { return metadata; }
    public void setMetadata(IssueMetadata metadata) { this.metadata = metadata; }
    
    public List<TrainingTask> getTrainingTasks() { return trainingTasks; }
    public void setTrainingTasks(List<TrainingTask> trainingTasks) { this.trainingTasks = trainingTasks; }
    
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    
    public LocalDateTime getProcessedAt() { return processedAt; }
    public void setProcessedAt(LocalDateTime processedAt) { this.processedAt = processedAt; }
    
    /**
     * Metadata about the issue for context
     */
    public static class IssueMetadata {
        @JsonProperty("status")
        private String status;
        
        @JsonProperty("status_category")
        private String statusCategory;
        
        @JsonProperty("priority")
        private String priority;
        
        @JsonProperty("issue_type")
        private String issueType;
        
        @JsonProperty("assignee")
        private String assignee;
        
        @JsonProperty("reporter")
        private String reporter;
        
        @JsonProperty("labels")
        private List<String> labels;
        
        @JsonProperty("components")
        private List<String> components;
        
        @JsonProperty("comment_count")
        private int commentCount;
        
        @JsonProperty("text_length")
        private int textLength;
        
        @JsonProperty("word_count")
        private int wordCount;
        
        // Constructors
        public IssueMetadata() {}
        
        // Getters and setters
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        
        public String getStatusCategory() { return statusCategory; }
        public void setStatusCategory(String statusCategory) { this.statusCategory = statusCategory; }
        
        public String getPriority() { return priority; }
        public void setPriority(String priority) { this.priority = priority; }
        
        public String getIssueType() { return issueType; }
        public void setIssueType(String issueType) { this.issueType = issueType; }
        
        public String getAssignee() { return assignee; }
        public void setAssignee(String assignee) { this.assignee = assignee; }
        
        public String getReporter() { return reporter; }
        public void setReporter(String reporter) { this.reporter = reporter; }
        
        public List<String> getLabels() { return labels; }
        public void setLabels(List<String> labels) { this.labels = labels; }
        
        public List<String> getComponents() { return components; }
        public void setComponents(List<String> components) { this.components = components; }
        
        public int getCommentCount() { return commentCount; }
        public void setCommentCount(int commentCount) { this.commentCount = commentCount; }
        
        public int getTextLength() { return textLength; }
        public void setTextLength(int textLength) { this.textLength = textLength; }
        
        public int getWordCount() { return wordCount; }
        public void setWordCount(int wordCount) { this.wordCount = wordCount; }
    }
    
    /**
     * Training task derived from the issue data
     */
    public static class TrainingTask {
        @JsonProperty("task_type")
        private TaskType taskType;
        
        @JsonProperty("input")
        private String input;
        
        @JsonProperty("target")
        private String target;
        
        @JsonProperty("context")
        private Map<String, Object> context;
        
        // Constructors
        public TrainingTask() {}
        
        public TrainingTask(TaskType taskType, String input, String target) {
            this.taskType = taskType;
            this.input = input;
            this.target = target;
        }
        
        // Getters and setters
        public TaskType getTaskType() { return taskType; }
        public void setTaskType(TaskType taskType) { this.taskType = taskType; }
        
        public String getInput() { return input; }
        public void setInput(String input) { this.input = input; }
        
        public String getTarget() { return target; }
        public void setTarget(String target) { this.target = target; }
        
        public Map<String, Object> getContext() { return context; }
        public void setContext(Map<String, Object> context) { this.context = context; }
    }
    
    /**
     * Types of training tasks that can be derived from Jira issues
     */
    public enum TaskType {
        @JsonProperty("summarization")
        SUMMARIZATION("Generate a concise summary of this issue"),
        
        @JsonProperty("classification")
        CLASSIFICATION("Classify the type/priority/status of this issue"),
        
        @JsonProperty("qna")
        QNA("Answer questions about this issue"),
        
        @JsonProperty("sentiment_analysis")
        SENTIMENT_ANALYSIS("Analyze the sentiment of comments"),
        
        @JsonProperty("entity_extraction")
        ENTITY_EXTRACTION("Extract entities from issue description"),
        
        @JsonProperty("resolution_prediction")
        RESOLUTION_PREDICTION("Predict resolution approach for this issue");
        
        private final String description;
        
        TaskType(String description) {
            this.description = description;
        }
        
        public String getDescription() {
            return description;
        }
    }
    
    @Override
    public String toString() {
        return "LLMTrainingData{" +
                "issueKey='" + issueKey + '\'' +
                ", projectKey='" + projectKey + '\'' +
                ", title='" + title + '\'' +
                ", textLength=" + (fullText != null ? fullText.length() : 0) +
                ", taskCount=" + (trainingTasks != null ? trainingTasks.size() : 0) +
                '}';
    }
}
