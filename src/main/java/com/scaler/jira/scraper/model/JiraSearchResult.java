package com.scaler.jira.scraper.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Represents the result of a Jira search API call.
 * This contains pagination information and the list of issues found.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class JiraSearchResult {
    
    @JsonProperty("expand")
    private String expand;
    
    @JsonProperty("startAt")
    private int startAt;
    
    @JsonProperty("maxResults")
    private int maxResults;
    
    @JsonProperty("total")
    private int total;
    
    @JsonProperty("issues")
    private List<JiraIssue> issues;
    
    // Constructors
    public JiraSearchResult() {}
    
    public JiraSearchResult(int startAt, int maxResults, int total, List<JiraIssue> issues) {
        this.startAt = startAt;
        this.maxResults = maxResults;
        this.total = total;
        this.issues = issues;
    }
    
    // Getters and setters
    public String getExpand() { return expand; }
    public void setExpand(String expand) { this.expand = expand; }
    
    public int getStartAt() { return startAt; }
    public void setStartAt(int startAt) { this.startAt = startAt; }
    
    public int getMaxResults() { return maxResults; }
    public void setMaxResults(int maxResults) { this.maxResults = maxResults; }
    
    public int getTotal() { return total; }
    public void setTotal(int total) { this.total = total; }
    
    public List<JiraIssue> getIssues() { return issues; }
    public void setIssues(List<JiraIssue> issues) { this.issues = issues; }
    
    // Utility methods
    
    /**
     * Check if there are more results available
     * @return true if there are more results to fetch
     */
    public boolean hasMoreResults() {
        return (startAt + maxResults) < total;
    }
    
    /**
     * Get the next start position for pagination
     * @return next start position, or -1 if no more results
     */
    public int getNextStartAt() {
        if (hasMoreResults()) {
            return startAt + maxResults;
        }
        return -1;
    }
    
    /**
     * Get the number of issues in this result
     * @return number of issues, or 0 if issues is null
     */
    public int getIssuesCount() {
        return issues != null ? issues.size() : 0;
    }
    
    /**
     * Check if this result is empty
     * @return true if no issues found
     */
    public boolean isEmpty() {
        return getIssuesCount() == 0;
    }
    
    @Override
    public String toString() {
        return "JiraSearchResult{" +
                "startAt=" + startAt +
                ", maxResults=" + maxResults +
                ", total=" + total +
                ", issuesCount=" + getIssuesCount() +
                ", hasMoreResults=" + hasMoreResults() +
                '}';
    }
}
