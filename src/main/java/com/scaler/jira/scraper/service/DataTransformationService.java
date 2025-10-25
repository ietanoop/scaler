package com.scaler.jira.scraper.service;

import com.scaler.jira.scraper.model.JiraIssue;
import com.scaler.jira.scraper.model.LLMTrainingData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Service responsible for transforming raw Jira issues into structured data
 * suitable for Large Language Model (LLM) training.
 */
public class DataTransformationService {
    
    private static final Logger logger = LoggerFactory.getLogger(DataTransformationService.class);
    
    // Text processing constants
    private static final int MIN_TEXT_LENGTH = 50;
    private static final int MAX_DESCRIPTION_LENGTH = 10000;
    private static final int MAX_COMMENT_LENGTH = 2000;
    private static final String NEWLINE = "\n";
    private static final String DOUBLE_NEWLINE = "\n\n";
    
    /**
     * Transform a Jira issue into LLM training data
     * 
     * @param jiraIssue The raw Jira issue
     * @return LLMTrainingData formatted for training
     */
    public LLMTrainingData transformIssue(JiraIssue jiraIssue) {
        if (jiraIssue == null || jiraIssue.getFields() == null) {
            logger.warn("Null issue or fields, skipping transformation");
            return null;
        }
        
        logger.debug("Transforming issue: {}", jiraIssue.getKey());
        
        LLMTrainingData trainingData = new LLMTrainingData();
        
        // Basic identification
        trainingData.setIssueId(jiraIssue.getId());
        trainingData.setIssueKey(jiraIssue.getKey());
        
        // Extract project information
        if (jiraIssue.getFields().getProject() != null) {
            trainingData.setProjectKey(jiraIssue.getFields().getProject().getKey());
            trainingData.setProjectName(jiraIssue.getFields().getProject().getName());
        }
        
        // Extract and clean content
        trainingData.setTitle(cleanText(jiraIssue.getFields().getSummary()));
        trainingData.setDescription(cleanAndTruncateText(jiraIssue.getFields().getDescription(), MAX_DESCRIPTION_LENGTH));
        
        // Extract comments
        trainingData.setComments(extractComments(jiraIssue));
        
        // Create full text for training
        trainingData.setFullText(createFullText(trainingData));
        
        // Extract metadata
        trainingData.setMetadata(extractMetadata(jiraIssue));
        
        // Set timestamps (convert from OffsetDateTime to LocalDateTime)
        if (jiraIssue.getFields().getCreated() != null) {
            trainingData.setCreatedAt(jiraIssue.getFields().getCreated().toLocalDateTime());
        }
        
        // Generate training tasks
        trainingData.setTrainingTasks(generateTrainingTasks(trainingData));
        
        logger.debug("Transformed issue {} - Text length: {}, Comments: {}, Tasks: {}", 
                    jiraIssue.getKey(), 
                    trainingData.getFullText() != null ? trainingData.getFullText().length() : 0,
                    trainingData.getComments() != null ? trainingData.getComments().size() : 0,
                    trainingData.getTrainingTasks() != null ? trainingData.getTrainingTasks().size() : 0);
        
        return trainingData;
    }
    
    /**
     * Transform multiple issues in batch
     * 
     * @param jiraIssues List of Jira issues
     * @return List of transformed training data, filtering out invalid entries
     */
    public List<LLMTrainingData> transformIssues(List<JiraIssue> jiraIssues) {
        if (jiraIssues == null || jiraIssues.isEmpty()) {
            return new ArrayList<>();
        }
        
        logger.info("Transforming {} issues", jiraIssues.size());
        
        List<LLMTrainingData> results = jiraIssues.stream()
                .map(this::transformIssue)
                .filter(Objects::nonNull)
                .filter(this::isValidTrainingData)
                .collect(Collectors.toList());
        
        logger.info("Successfully transformed {} out of {} issues", results.size(), jiraIssues.size());
        
        return results;
    }
    
    /**
     * Extract and clean comments from a Jira issue
     */
    private List<String> extractComments(JiraIssue jiraIssue) {
        if (jiraIssue.getFields().getComments() == null || 
            jiraIssue.getFields().getComments().getComments() == null) {
            return new ArrayList<>();
        }
        
        return jiraIssue.getFields().getComments().getComments().stream()
                .filter(comment -> comment.getBody() != null && !comment.getBody().trim().isEmpty())
                .map(comment -> cleanAndTruncateText(comment.getBody(), MAX_COMMENT_LENGTH))
                .filter(comment -> comment.length() >= MIN_TEXT_LENGTH)
                .collect(Collectors.toList());
    }
    
    /**
     * Create full text combining title, description, and comments
     */
    private String createFullText(LLMTrainingData trainingData) {
        StringBuilder fullText = new StringBuilder();
        
        // Add title
        if (trainingData.getTitle() != null && !trainingData.getTitle().isEmpty()) {
            fullText.append("Title: ").append(trainingData.getTitle()).append(DOUBLE_NEWLINE);
        }
        
        // Add description
        if (trainingData.getDescription() != null && !trainingData.getDescription().isEmpty()) {
            fullText.append("Description: ").append(trainingData.getDescription()).append(DOUBLE_NEWLINE);
        }
        
        // Add comments
        if (trainingData.getComments() != null && !trainingData.getComments().isEmpty()) {
            fullText.append("Comments:").append(NEWLINE);
            for (int i = 0; i < trainingData.getComments().size(); i++) {
                fullText.append("Comment ").append(i + 1).append(": ")
                        .append(trainingData.getComments().get(i)).append(NEWLINE);
            }
        }
        
        return fullText.toString().trim();
    }
    
    /**
     * Extract metadata from Jira issue
     */
    private LLMTrainingData.IssueMetadata extractMetadata(JiraIssue jiraIssue) {
        LLMTrainingData.IssueMetadata metadata = new LLMTrainingData.IssueMetadata();
        
        JiraIssue.IssueFields fields = jiraIssue.getFields();
        
        // Status information
        if (fields.getStatus() != null) {
            metadata.setStatus(fields.getStatus().getName());
            if (fields.getStatus().getStatusCategory() != null) {
                metadata.setStatusCategory(fields.getStatus().getStatusCategory().getName());
            }
        }
        
        // Priority
        if (fields.getPriority() != null) {
            metadata.setPriority(fields.getPriority().getName());
        }
        
        // Issue type
        if (fields.getIssueType() != null) {
            metadata.setIssueType(fields.getIssueType().getName());
        }
        
        // Assignee and reporter
        if (fields.getAssignee() != null) {
            metadata.setAssignee(fields.getAssignee().getDisplayName());
        }
        if (fields.getReporter() != null) {
            metadata.setReporter(fields.getReporter().getDisplayName());
        }
        
        // Labels
        if (fields.getLabels() != null) {
            metadata.setLabels(new ArrayList<>(fields.getLabels()));
        }
        
        // Components
        if (fields.getComponents() != null) {
            metadata.setComponents(fields.getComponents().stream()
                    .map(JiraIssue.Component::getName)
                    .collect(Collectors.toList()));
        }
        
        // Comment count
        if (fields.getComments() != null) {
            metadata.setCommentCount(fields.getComments().getTotal());
        }
        
        // Text statistics (will be set later in createFullText)
        String description = fields.getDescription() != null ? fields.getDescription() : "";
        metadata.setTextLength(description.length());
        metadata.setWordCount(countWords(description));
        
        return metadata;
    }
    
    /**
     * Generate training tasks from the issue data
     */
    private List<LLMTrainingData.TrainingTask> generateTrainingTasks(LLMTrainingData trainingData) {
        List<LLMTrainingData.TrainingTask> tasks = new ArrayList<>();
        
        // Summarization task
        if (trainingData.getFullText() != null && trainingData.getFullText().length() > 200) {
            LLMTrainingData.TrainingTask summaryTask = new LLMTrainingData.TrainingTask();
            summaryTask.setTaskType(LLMTrainingData.TaskType.SUMMARIZATION);
            summaryTask.setInput(trainingData.getFullText());
            summaryTask.setTarget(generateSummary(trainingData));
            tasks.add(summaryTask);
        }
        
        // Classification task
        if (trainingData.getMetadata() != null) {
            LLMTrainingData.TrainingTask classificationTask = new LLMTrainingData.TrainingTask();
            classificationTask.setTaskType(LLMTrainingData.TaskType.CLASSIFICATION);
            classificationTask.setInput(trainingData.getTitle() + "\n" + trainingData.getDescription());
            classificationTask.setTarget(generateClassificationTarget(trainingData.getMetadata()));
            tasks.add(classificationTask);
        }
        
        // QnA task
        if (trainingData.getFullText() != null) {
            List<LLMTrainingData.TrainingTask> qnaTasks = generateQnATasks(trainingData);
            tasks.addAll(qnaTasks);
        }
        
        // Entity extraction task
        if (trainingData.getDescription() != null && !trainingData.getDescription().isEmpty()) {
            LLMTrainingData.TrainingTask entityTask = new LLMTrainingData.TrainingTask();
            entityTask.setTaskType(LLMTrainingData.TaskType.ENTITY_EXTRACTION);
            entityTask.setInput(trainingData.getDescription());
            entityTask.setTarget(generateEntityExtractionTarget(trainingData));
            tasks.add(entityTask);
        }
        
        return tasks;
    }
    
    /**
     * Generate a summary for the issue
     */
    private String generateSummary(LLMTrainingData trainingData) {
        // Simple summary generation - in practice, this could be more sophisticated
        StringBuilder summary = new StringBuilder();
        
        if (trainingData.getTitle() != null) {
            summary.append(trainingData.getTitle());
        }
        
        if (trainingData.getMetadata() != null) {
            if (trainingData.getMetadata().getIssueType() != null) {
                summary.append(" [").append(trainingData.getMetadata().getIssueType()).append("]");
            }
            if (trainingData.getMetadata().getPriority() != null) {
                summary.append(" Priority: ").append(trainingData.getMetadata().getPriority());
            }
            if (trainingData.getMetadata().getStatus() != null) {
                summary.append(" Status: ").append(trainingData.getMetadata().getStatus());
            }
        }
        
        return summary.toString();
    }
    
    /**
     * Generate classification target
     */
    private String generateClassificationTarget(LLMTrainingData.IssueMetadata metadata) {
        Map<String, String> classification = new HashMap<>();
        
        if (metadata.getIssueType() != null) {
            classification.put("type", metadata.getIssueType());
        }
        if (metadata.getPriority() != null) {
            classification.put("priority", metadata.getPriority());
        }
        if (metadata.getStatus() != null) {
            classification.put("status", metadata.getStatus());
        }
        if (metadata.getStatusCategory() != null) {
            classification.put("status_category", metadata.getStatusCategory());
        }
        
        return classification.toString();
    }
    
    /**
     * Generate QnA tasks from issue content
     */
    private List<LLMTrainingData.TrainingTask> generateQnATasks(LLMTrainingData trainingData) {
        List<LLMTrainingData.TrainingTask> qnaTasks = new ArrayList<>();
        
        // Basic QnA pairs
        String[] questions = {
                "What is this issue about?",
                "What is the status of this issue?",
                "What is the priority of this issue?",
                "Who is assigned to this issue?",
                "What project does this issue belong to?"
        };
        
        String[] answers = {
                trainingData.getTitle(),
                trainingData.getMetadata() != null ? trainingData.getMetadata().getStatus() : "Unknown",
                trainingData.getMetadata() != null ? trainingData.getMetadata().getPriority() : "Unknown",
                trainingData.getMetadata() != null ? trainingData.getMetadata().getAssignee() : "Unassigned",
                trainingData.getProjectName() != null ? trainingData.getProjectName() : trainingData.getProjectKey()
        };
        
        for (int i = 0; i < questions.length && i < answers.length; i++) {
            if (answers[i] != null && !answers[i].isEmpty() && !answers[i].equals("Unknown")) {
                LLMTrainingData.TrainingTask qnaTask = new LLMTrainingData.TrainingTask();
                qnaTask.setTaskType(LLMTrainingData.TaskType.QNA);
                qnaTask.setInput(questions[i] + "\n\nContext: " + trainingData.getFullText());
                qnaTask.setTarget(answers[i]);
                qnaTasks.add(qnaTask);
            }
        }
        
        return qnaTasks;
    }
    
    /**
     * Generate entity extraction target
     */
    private String generateEntityExtractionTarget(LLMTrainingData trainingData) {
        List<String> entities = new ArrayList<>();
        
        if (trainingData.getProjectKey() != null) {
            entities.add("PROJECT:" + trainingData.getProjectKey());
        }
        
        if (trainingData.getMetadata() != null) {
            if (trainingData.getMetadata().getComponents() != null) {
                trainingData.getMetadata().getComponents().forEach(comp -> entities.add("COMPONENT:" + comp));
            }
            if (trainingData.getMetadata().getLabels() != null) {
                trainingData.getMetadata().getLabels().forEach(label -> entities.add("LABEL:" + label));
            }
        }
        
        return String.join(", ", entities);
    }
    
    /**
     * Clean and normalize text
     */
    private String cleanText(String text) {
        if (text == null) {
            return null;
        }
        
        return text.trim()
                .replaceAll("\\s+", " ")  // Normalize whitespace
                .replaceAll("[\\r\\n]+", "\n");  // Normalize line breaks
    }
    
    /**
     * Clean text and truncate if too long
     */
    private String cleanAndTruncateText(String text, int maxLength) {
        String cleaned = cleanText(text);
        if (cleaned == null) {
            return null;
        }
        
        if (cleaned.length() > maxLength) {
            cleaned = cleaned.substring(0, maxLength - 3) + "...";
        }
        
        return cleaned;
    }
    
    /**
     * Count words in text
     */
    private int countWords(String text) {
        if (text == null || text.trim().isEmpty()) {
            return 0;
        }
        
        return text.trim().split("\\s+").length;
    }
    
    /**
     * Validate that training data is suitable for ML training
     */
    private boolean isValidTrainingData(LLMTrainingData data) {
        // Must have basic content
        if (data.getTitle() == null || data.getTitle().trim().isEmpty()) {
            logger.debug("Skipping issue {} - no title", data.getIssueKey());
            return false;
        }
        
        // Must have sufficient text content
        if (data.getFullText() == null || data.getFullText().length() < MIN_TEXT_LENGTH) {
            logger.debug("Skipping issue {} - insufficient text content", data.getIssueKey());
            return false;
        }
        
        // Must have at least one training task
        if (data.getTrainingTasks() == null || data.getTrainingTasks().isEmpty()) {
            logger.debug("Skipping issue {} - no training tasks generated", data.getIssueKey());
            return false;
        }
        
        return true;
    }
}
