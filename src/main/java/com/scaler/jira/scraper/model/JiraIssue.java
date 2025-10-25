package com.scaler.jira.scraper.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Represents a Jira issue with all its metadata, description, and comments.
 * This is the main data model for scraped Jira issues.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class JiraIssue {
    
    @JsonProperty("id")
    private String id;
    
    @JsonProperty("key")
    private String key;
    
    @JsonProperty("self")
    private String self;
    
    @JsonProperty("fields")
    private IssueFields fields;
    
    // Constructors
    public JiraIssue() {}
    
    public JiraIssue(String id, String key, String self, IssueFields fields) {
        this.id = id;
        this.key = key;
        this.self = self;
        this.fields = fields;
    }
    
    // Getters and setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    
    public String getKey() { return key; }
    public void setKey(String key) { this.key = key; }
    
    public String getSelf() { return self; }
    public void setSelf(String self) { this.self = self; }
    
    public IssueFields getFields() { return fields; }
    public void setFields(IssueFields fields) { this.fields = fields; }
    
    /**
     * Issue fields containing all the detailed information
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class IssueFields {
        
        @JsonProperty("summary")
        private String summary;
        
        @JsonProperty("description")
        private String description;
        
        @JsonProperty("status")
        private IssueStatus status;
        
        @JsonProperty("priority")
        private IssuePriority priority;
        
        @JsonProperty("issuetype")
        private IssueType issueType;
        
        @JsonProperty("project")
        private Project project;
        
        @JsonProperty("assignee")
        private User assignee;
        
        @JsonProperty("reporter")
        private User reporter;
        
        @JsonProperty("created")
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss.SSSZ")
        private OffsetDateTime created;
        
        @JsonProperty("updated")
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss.SSSZ")
        private OffsetDateTime updated;
        
        @JsonProperty("labels")
        private List<String> labels;
        
        @JsonProperty("components")
        private List<Component> components;
        
        @JsonProperty("comment")
        private CommentCollection comments;
        
        // Constructors
        public IssueFields() {}
        
        // Getters and setters
        public String getSummary() { return summary; }
        public void setSummary(String summary) { this.summary = summary; }
        
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        
        public IssueStatus getStatus() { return status; }
        public void setStatus(IssueStatus status) { this.status = status; }
        
        public IssuePriority getPriority() { return priority; }
        public void setPriority(IssuePriority priority) { this.priority = priority; }
        
        public IssueType getIssueType() { return issueType; }
        public void setIssueType(IssueType issueType) { this.issueType = issueType; }
        
        public Project getProject() { return project; }
        public void setProject(Project project) { this.project = project; }
        
        public User getAssignee() { return assignee; }
        public void setAssignee(User assignee) { this.assignee = assignee; }
        
        public User getReporter() { return reporter; }
        public void setReporter(User reporter) { this.reporter = reporter; }
        
        public OffsetDateTime getCreated() { return created; }
        public void setCreated(OffsetDateTime created) { this.created = created; }
        
        public OffsetDateTime getUpdated() { return updated; }
        public void setUpdated(OffsetDateTime updated) { this.updated = updated; }
        
        public List<String> getLabels() { return labels; }
        public void setLabels(List<String> labels) { this.labels = labels; }
        
        public List<Component> getComponents() { return components; }
        public void setComponents(List<Component> components) { this.components = components; }
        
        public CommentCollection getComments() { return comments; }
        public void setComments(CommentCollection comments) { this.comments = comments; }
    }
    
    /**
     * Issue status information
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class IssueStatus {
        @JsonProperty("id")
        private String id;
        
        @JsonProperty("name")
        private String name;
        
        @JsonProperty("description")
        private String description;
        
        @JsonProperty("statusCategory")
        private StatusCategory statusCategory;
        
        // Constructors
        public IssueStatus() {}
        
        // Getters and setters
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        
        public StatusCategory getStatusCategory() { return statusCategory; }
        public void setStatusCategory(StatusCategory statusCategory) { this.statusCategory = statusCategory; }
    }
    
    /**
     * Status category (To Do, In Progress, Done, etc.)
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class StatusCategory {
        @JsonProperty("id")
        private Integer id;
        
        @JsonProperty("key")
        private String key;
        
        @JsonProperty("name")
        private String name;
        
        // Constructors
        public StatusCategory() {}
        
        // Getters and setters
        public Integer getId() { return id; }
        public void setId(Integer id) { this.id = id; }
        
        public String getKey() { return key; }
        public void setKey(String key) { this.key = key; }
        
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
    }
    
    /**
     * Issue priority information
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class IssuePriority {
        @JsonProperty("id")
        private String id;
        
        @JsonProperty("name")
        private String name;
        
        @JsonProperty("iconUrl")
        private String iconUrl;
        
        // Constructors
        public IssuePriority() {}
        
        // Getters and setters
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        
        public String getIconUrl() { return iconUrl; }
        public void setIconUrl(String iconUrl) { this.iconUrl = iconUrl; }
    }
    
    /**
     * Issue type information (Bug, Story, Task, etc.)
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class IssueType {
        @JsonProperty("id")
        private String id;
        
        @JsonProperty("name")
        private String name;
        
        @JsonProperty("description")
        private String description;
        
        @JsonProperty("iconUrl")
        private String iconUrl;
        
        @JsonProperty("subtask")
        private boolean subtask;
        
        // Constructors
        public IssueType() {}
        
        // Getters and setters
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        
        public String getIconUrl() { return iconUrl; }
        public void setIconUrl(String iconUrl) { this.iconUrl = iconUrl; }
        
        public boolean isSubtask() { return subtask; }
        public void setSubtask(boolean subtask) { this.subtask = subtask; }
    }
    
    /**
     * Project information
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Project {
        @JsonProperty("id")
        private String id;
        
        @JsonProperty("key")
        private String key;
        
        @JsonProperty("name")
        private String name;
        
        @JsonProperty("description")
        private String description;
        
        @JsonProperty("lead")
        private User lead;
        
        // Constructors
        public Project() {}
        
        // Getters and setters
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        
        public String getKey() { return key; }
        public void setKey(String key) { this.key = key; }
        
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        
        public User getLead() { return lead; }
        public void setLead(User lead) { this.lead = lead; }
    }
    
    /**
     * User information (for assignee, reporter, etc.)
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class User {
        @JsonProperty("key")
        private String key;
        
        @JsonProperty("name")
        private String name;
        
        @JsonProperty("displayName")
        private String displayName;
        
        @JsonProperty("emailAddress")
        private String emailAddress;
        
        @JsonProperty("active")
        private boolean active;
        
        // Constructors
        public User() {}
        
        // Getters and setters
        public String getKey() { return key; }
        public void setKey(String key) { this.key = key; }
        
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        
        public String getDisplayName() { return displayName; }
        public void setDisplayName(String displayName) { this.displayName = displayName; }
        
        public String getEmailAddress() { return emailAddress; }
        public void setEmailAddress(String emailAddress) { this.emailAddress = emailAddress; }
        
        public boolean isActive() { return active; }
        public void setActive(boolean active) { this.active = active; }
    }
    
    /**
     * Component information
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Component {
        @JsonProperty("id")
        private String id;
        
        @JsonProperty("name")
        private String name;
        
        @JsonProperty("description")
        private String description;
        
        // Constructors
        public Component() {}
        
        // Getters and setters
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
    }
    
    /**
     * Collection of comments with pagination info
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class CommentCollection {
        @JsonProperty("startAt")
        private int startAt;
        
        @JsonProperty("maxResults")
        private int maxResults;
        
        @JsonProperty("total")
        private int total;
        
        @JsonProperty("comments")
        private List<Comment> comments;
        
        // Constructors
        public CommentCollection() {}
        
        // Getters and setters
        public int getStartAt() { return startAt; }
        public void setStartAt(int startAt) { this.startAt = startAt; }
        
        public int getMaxResults() { return maxResults; }
        public void setMaxResults(int maxResults) { this.maxResults = maxResults; }
        
        public int getTotal() { return total; }
        public void setTotal(int total) { this.total = total; }
        
        public List<Comment> getComments() { return comments; }
        public void setComments(List<Comment> comments) { this.comments = comments; }
    }
    
    /**
     * Individual comment
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Comment {
        @JsonProperty("id")
        private String id;
        
        @JsonProperty("author")
        private User author;
        
        @JsonProperty("body")
        private String body;
        
        @JsonProperty("created")
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss.SSSZ")
        private OffsetDateTime created;
        
        @JsonProperty("updated")
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss.SSSZ")
        private OffsetDateTime updated;
        
        // Constructors
        public Comment() {}
        
        // Getters and setters
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        
        public User getAuthor() { return author; }
        public void setAuthor(User author) { this.author = author; }
        
        public String getBody() { return body; }
        public void setBody(String body) { this.body = body; }
        
        public OffsetDateTime getCreated() { return created; }
        public void setCreated(OffsetDateTime created) { this.created = created; }
        
        public OffsetDateTime getUpdated() { return updated; }
        public void setUpdated(OffsetDateTime updated) { this.updated = updated; }
    }
    
    // Utility methods
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        JiraIssue jiraIssue = (JiraIssue) o;
        return Objects.equals(id, jiraIssue.id) && Objects.equals(key, jiraIssue.key);
    }
    
    @Override
    public int hashCode() {
        return Objects.hash(id, key);
    }
    
    @Override
    public String toString() {
        return "JiraIssue{" +
                "id='" + id + '\'' +
                ", key='" + key + '\'' +
                ", summary='" + (fields != null ? fields.getSummary() : null) + '\'' +
                '}';
    }
}
