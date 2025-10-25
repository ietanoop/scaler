package com.scaler.jira.scraper.service;

import com.scaler.jira.scraper.model.JiraIssue;
import com.scaler.jira.scraper.model.LLMTrainingData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for DataTransformationService
 */
public class DataTransformationServiceTest {

    private DataTransformationService transformationService;

    @BeforeEach
    void setUp() {
        transformationService = new DataTransformationService();
    }

    @Test
    void testTransformIssue_ValidIssue_ShouldTransformSuccessfully() {
        // Arrange
        JiraIssue issue = createSampleJiraIssue();

        // Act
        LLMTrainingData result = transformationService.transformIssue(issue);

        // Assert
        assertNotNull(result);
        assertEquals("KAFKA-12345", result.getIssueKey());
        assertEquals("KAFKA", result.getProjectKey());
        assertEquals("Sample Issue Title", result.getTitle());
        assertNotNull(result.getFullText());
        assertTrue(result.getFullText().contains("Sample Issue Title"));
        assertTrue(result.getFullText().contains("This is a comprehensive sample description"));
        assertNotNull(result.getTrainingTasks());
        assertFalse(result.getTrainingTasks().isEmpty());
    }

    @Test
    void testTransformIssue_NullIssue_ShouldReturnNull() {
        // Act
        LLMTrainingData result = transformationService.transformIssue(null);

        // Assert
        assertNull(result);
    }

    @Test
    void testTransformIssue_NullFields_ShouldReturnNull() {
        // Arrange
        JiraIssue issue = new JiraIssue();
        issue.setId("123");
        issue.setKey("TEST-123");
        // fields is null

        // Act
        LLMTrainingData result = transformationService.transformIssue(issue);

        // Assert
        assertNull(result);
    }

    @Test
    void testTransformIssues_ValidList_ShouldTransformAll() {
        // Arrange
        List<JiraIssue> issues = Arrays.asList(
            createSampleJiraIssue(),
            createAnotherSampleJiraIssue()
        );

        // Act
        List<LLMTrainingData> results = transformationService.transformIssues(issues);

        // Assert
        assertNotNull(results);
        assertEquals(2, results.size());
        
        // Verify first issue
        LLMTrainingData first = results.get(0);
        assertEquals("KAFKA-12345", first.getIssueKey());
        
        // Verify second issue
        LLMTrainingData second = results.get(1);
        assertEquals("SPARK-67890", second.getIssueKey());
    }

    @Test
    void testTransformIssues_EmptyList_ShouldReturnEmptyList() {
        // Act
        List<LLMTrainingData> results = transformationService.transformIssues(Arrays.asList());

        // Assert
        assertNotNull(results);
        assertTrue(results.isEmpty());
    }

    @Test
    void testTransformIssue_WithComments_ShouldIncludeComments() {
        // Arrange
        JiraIssue issue = createSampleJiraIssue();
        
        // Add comments
        JiraIssue.CommentCollection comments = new JiraIssue.CommentCollection();
        comments.setTotal(2);
        
        JiraIssue.Comment comment1 = new JiraIssue.Comment();
        comment1.setId("1");
        comment1.setBody("This is the first comment with enough content to be included");
        comment1.setCreated(OffsetDateTime.now(ZoneOffset.UTC).minusDays(1));
        
        JiraIssue.Comment comment2 = new JiraIssue.Comment();
        comment2.setId("2");
        comment2.setBody("This is the second comment with sufficient length for processing");
        comment2.setCreated(OffsetDateTime.now(ZoneOffset.UTC));
        
        comments.setComments(Arrays.asList(comment1, comment2));
        issue.getFields().setComments(comments);

        // Act
        LLMTrainingData result = transformationService.transformIssue(issue);

        // Assert
        assertNotNull(result);
        assertNotNull(result.getComments());
        assertEquals(2, result.getComments().size());
        assertTrue(result.getFullText().contains("Comment 1:"));
        assertTrue(result.getFullText().contains("Comment 2:"));
        assertEquals(2, result.getMetadata().getCommentCount());
    }

    @Test
    void testTransformIssue_TrainingTasksGeneration() {
        // Arrange
        JiraIssue issue = createSampleJiraIssue();

        // Act
        LLMTrainingData result = transformationService.transformIssue(issue);

        // Assert
        assertNotNull(result.getTrainingTasks());
        assertFalse(result.getTrainingTasks().isEmpty());
        
        // Should have at least summarization and classification tasks
        List<LLMTrainingData.TaskType> taskTypes = result.getTrainingTasks().stream()
            .map(LLMTrainingData.TrainingTask::getTaskType)
            .collect(java.util.stream.Collectors.toList());
        
        assertTrue(taskTypes.contains(LLMTrainingData.TaskType.SUMMARIZATION));
        assertTrue(taskTypes.contains(LLMTrainingData.TaskType.CLASSIFICATION));
    }

    @Test
    void testTransformIssue_MetadataExtraction() {
        // Arrange
        JiraIssue issue = createSampleJiraIssue();

        // Act
        LLMTrainingData result = transformationService.transformIssue(issue);

        // Assert
        assertNotNull(result.getMetadata());
        assertEquals("Open", result.getMetadata().getStatus());
        assertEquals("High", result.getMetadata().getPriority());
        assertEquals("Bug", result.getMetadata().getIssueType());
        assertEquals("John Doe", result.getMetadata().getAssignee());
        assertEquals("Jane Smith", result.getMetadata().getReporter());
    }

    private JiraIssue createSampleJiraIssue() {
        JiraIssue issue = new JiraIssue();
        issue.setId("12345");
        issue.setKey("KAFKA-12345");
        
        JiraIssue.IssueFields fields = new JiraIssue.IssueFields();
        fields.setSummary("Sample Issue Title");
        fields.setDescription("This is a comprehensive sample description that provides sufficient content for testing the transformation service functionality. " +
                "The description needs to be long enough to trigger the creation of a summarization training task, which requires more than 200 characters " +
                "in the full text when combined with the title. This extended description should meet that requirement and allow all training tasks to be generated properly " +
                "during the transformation process, including summarization, classification, question-answer, and entity extraction tasks.");
        fields.setCreated(OffsetDateTime.now(ZoneOffset.UTC).minusDays(7));
        fields.setUpdated(OffsetDateTime.now(ZoneOffset.UTC).minusDays(1));
        
        // Project
        JiraIssue.Project project = new JiraIssue.Project();
        project.setId("1");
        project.setKey("KAFKA");
        project.setName("Apache Kafka");
        fields.setProject(project);
        
        // Status
        JiraIssue.IssueStatus status = new JiraIssue.IssueStatus();
        status.setId("1");
        status.setName("Open");
        fields.setStatus(status);
        
        // Priority
        JiraIssue.IssuePriority priority = new JiraIssue.IssuePriority();
        priority.setId("2");
        priority.setName("High");
        fields.setPriority(priority);
        
        // Issue Type
        JiraIssue.IssueType issueType = new JiraIssue.IssueType();
        issueType.setId("1");
        issueType.setName("Bug");
        fields.setIssueType(issueType);
        
        // Assignee
        JiraIssue.User assignee = new JiraIssue.User();
        assignee.setName("john.doe");
        assignee.setDisplayName("John Doe");
        fields.setAssignee(assignee);
        
        // Reporter
        JiraIssue.User reporter = new JiraIssue.User();
        reporter.setName("jane.smith");
        reporter.setDisplayName("Jane Smith");
        fields.setReporter(reporter);
        
        // Labels
        fields.setLabels(Arrays.asList("bug", "high-priority"));
        
        // Components
        JiraIssue.Component component = new JiraIssue.Component();
        component.setId("1");
        component.setName("Core");
        fields.setComponents(Arrays.asList(component));
        
        issue.setFields(fields);
        return issue;
    }

    private JiraIssue createAnotherSampleJiraIssue() {
        JiraIssue issue = new JiraIssue();
        issue.setId("67890");
        issue.setKey("SPARK-67890");
        
        JiraIssue.IssueFields fields = new JiraIssue.IssueFields();
        fields.setSummary("Another Sample Issue");
        fields.setDescription("This is another sample description for testing multiple issue transformation.");
        fields.setCreated(OffsetDateTime.now(ZoneOffset.UTC).minusDays(5));
        fields.setUpdated(OffsetDateTime.now(ZoneOffset.UTC));
        
        // Project
        JiraIssue.Project project = new JiraIssue.Project();
        project.setId("2");
        project.setKey("SPARK");
        project.setName("Apache Spark");
        fields.setProject(project);
        
        // Status
        JiraIssue.IssueStatus status = new JiraIssue.IssueStatus();
        status.setId("2");
        status.setName("In Progress");
        fields.setStatus(status);
        
        issue.setFields(fields);
        return issue;
    }
}
