package com.scaler.jira.scraper.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.scaler.jira.scraper.client.JiraApiClient;
import com.scaler.jira.scraper.config.JiraScraperConfig;
import com.scaler.jira.scraper.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Main service that orchestrates the entire Jira scraping operation.
 * Coordinates API calls, data transformation, persistence, and checkpoint management.
 */
public class JiraScrapingService {
    
    private static final Logger logger = LoggerFactory.getLogger(JiraScrapingService.class);
    
    private final JiraScraperConfig config;
    private final ResilientJiraService jiraService;
    private final DataTransformationService transformationService;
    private final CheckpointService checkpointService;
    private final ObjectMapper objectMapper;
    
    // Output file paths
    private final Path outputDirectory;
    private final Path rawDataFile;
    private final Path transformedDataFile;
    
    // Progress tracking
    private final AtomicBoolean isRunning;
    private final AtomicLong totalIssuesProcessed;
    private final AtomicLong totalIssuesTransformed;
    
    // Batch processing
    private final List<JiraIssue> rawIssueBatch;
    private final List<LLMTrainingData> transformedBatch;
    private final int batchSize;
    private final int flushInterval;
    
    public JiraScrapingService(JiraScraperConfig config) {
        this.config = config;
        
        // Initialize services
        JiraApiClient apiClient = new JiraApiClient(config.getJira());
        this.jiraService = new ResilientJiraService(apiClient, config.getResilience());
        this.transformationService = new DataTransformationService();
        this.checkpointService = new CheckpointService(config.getScraping());
        
        // Initialize JSON mapper
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        
        // Initialize file paths
        this.outputDirectory = Paths.get(config.getScraping().getOutput().getDirectory());
        this.rawDataFile = outputDirectory.resolve(config.getScraping().getOutput().getRawDataFile());
        this.transformedDataFile = outputDirectory.resolve(config.getScraping().getOutput().getTransformedDataFile());
        
        // Initialize progress tracking
        this.isRunning = new AtomicBoolean(false);
        this.totalIssuesProcessed = new AtomicLong(0);
        this.totalIssuesTransformed = new AtomicLong(0);
        
        // Initialize batch processing
        this.batchSize = config.getScraping().getBatch().getSize();
        this.flushInterval = config.getScraping().getBatch().getFlushInterval();
        this.rawIssueBatch = new ArrayList<>();
        this.transformedBatch = new ArrayList<>();
        
        // Create output directory
        try {
            Files.createDirectories(outputDirectory);
        } catch (IOException e) {
            throw new RuntimeException("Failed to create output directory: " + outputDirectory, e);
        }
        
        logger.info("JiraScrapingService initialized - Output directory: {}", outputDirectory);
    }
    
    /**
     * Start the scraping process
     * 
     * @throws ScrapingException if scraping fails
     */
    public void startScraping() throws ScrapingException {
        if (!isRunning.compareAndSet(false, true)) {
            throw new ScrapingException("Scraping is already running");
        }
        
        logger.info("Starting Jira scraping process");
        
        try {
            // Initialize or resume from checkpoint
            String configHash = CheckpointService.generateConfigurationHash(config);
            ScrapingCheckpoint checkpoint = checkpointService.initializeOrResumeSession(configHash);
            
            // Set up output files
            setupOutputFiles(checkpoint);
            
            // Process all configured projects
            List<String> projects = config.getJira().getProjects();
            checkpoint.setTotalProjects(projects.size());
            checkpointService.setProjectInfo(projects.size(), null);
            
            for (String projectKey : projects) {
                if (!isRunning.get()) {
                    logger.info("Scraping interrupted, stopping");
                    break;
                }
                
                logger.info("Processing project: {}", projectKey);
                checkpointService.setProjectInfo(projects.size(), projectKey);
                
                try {
                    processProject(projectKey, checkpoint);
                    checkpointService.completeProject(projectKey);
                    logger.info("Completed project: {}", projectKey);
                } catch (Exception e) {
                    logger.error("Failed to process project: " + projectKey, e);
                    checkpointService.recordError(projectKey);
                    
                    // Continue with next project instead of failing entirely
                    continue;
                }
            }
            
            // Flush any remaining batches
            flushBatches();
            
            // Mark as completed
            checkpointService.markCompleted();
            
            // Print final statistics
            printFinalStatistics();
            
            logger.info("Jira scraping completed successfully");
            
        } catch (Exception e) {
            logger.error("Scraping failed", e);
            checkpointService.markFailed();
            throw new ScrapingException("Scraping failed", e);
        } finally {
            isRunning.set(false);
        }
    }
    
    /**
     * Stop the scraping process gracefully
     */
    public void stopScraping() {
        logger.info("Stopping scraping process...");
        isRunning.set(false);
    }
    
    /**
     * Get current scraping statistics
     * 
     * @return ScrapingStatistics object
     */
    public ScrapingStatistics getStatistics() {
        ScrapingCheckpoint checkpoint = checkpointService.getCurrentCheckpoint();
        return new ScrapingStatistics(
            checkpoint,
            totalIssuesProcessed.get(),
            totalIssuesTransformed.get(),
            jiraService.getCircuitBreakerMetrics(),
            jiraService.getRetryMetrics()
        );
    }
    
    /**
     * Check if scraping is currently running
     * 
     * @return true if scraping is active
     */
    public boolean isRunning() {
        return isRunning.get();
    }
    
    /**
     * Process a single project
     */
    private void processProject(String projectKey, ScrapingCheckpoint checkpoint) throws ScrapingException {
        logger.info("Starting to process project: {}", projectKey);
        
        try {
            // Get project progress from checkpoint
            ScrapingCheckpoint.ProjectProgress progress = checkpoint.getProjectProgress()
                .computeIfAbsent(projectKey, ScrapingCheckpoint.ProjectProgress::new);
            
            int startAt = progress.getLastStartAt();
            int maxResults = config.getJira().getApi().getMaxResults();
            boolean hasMoreResults = true;
            
            // First call to get total count
            if (progress.getTotalIssues() == 0) {
                JiraSearchResult initialResult = jiraService.searchIssues(projectKey, 0, 1);
                progress.setTotalIssues(initialResult.getTotal());
                checkpointService.setProjectTotalIssues(projectKey, initialResult.getTotal());
                
                logger.info("Project {} has {} total issues", projectKey, initialResult.getTotal());
                
                if (initialResult.getTotal() == 0) {
                    logger.warn("Project {} has no issues, skipping", projectKey);
                    return;
                }
            }
            
            // Process issues in batches with pagination
            while (hasMoreResults && isRunning.get()) {
                logger.debug("Fetching issues for project {} - startAt: {}, maxResults: {}", 
                           projectKey, startAt, maxResults);
                
                JiraSearchResult searchResult = jiraService.searchIssues(projectKey, startAt, maxResults);
                
                if (searchResult.isEmpty()) {
                    logger.info("No more issues found for project: {}", projectKey);
                    break;
                }
                
                // Process each issue in the result
                for (JiraIssue issue : searchResult.getIssues()) {
                    if (!isRunning.get()) {
                        break;
                    }
                    
                    processIssue(issue, projectKey);
                    checkpointService.updateProgress(projectKey, issue.getKey(), startAt);
                }
                
                // Update pagination
                startAt = searchResult.getNextStartAt();
                hasMoreResults = searchResult.hasMoreResults();
                
                // Check if we should flush batches
                if (totalIssuesProcessed.get() % flushInterval == 0) {
                    flushBatches();
                }
                
                logger.debug("Processed {} issues from project {} (total processed: {})", 
                           searchResult.getIssuesCount(), projectKey, totalIssuesProcessed.get());
            }
            
        } catch (ResilientJiraService.JiraServiceException e) {
            throw new ScrapingException("Failed to process project: " + projectKey, e);
        }
    }
    
    /**
     * Process a single issue
     */
    private void processIssue(JiraIssue issue, String projectKey) {
        try {
            // Add to raw data batch
            synchronized (rawIssueBatch) {
                rawIssueBatch.add(issue);
            }
            
            // Transform issue for LLM training
            LLMTrainingData trainingData = transformationService.transformIssue(issue);
            if (trainingData != null) {
                synchronized (transformedBatch) {
                    transformedBatch.add(trainingData);
                }
                totalIssuesTransformed.incrementAndGet();
            }
            
            totalIssuesProcessed.incrementAndGet();
            
            // Flush batches if they're full
            boolean shouldFlush = false;
            synchronized (rawIssueBatch) {
                if (rawIssueBatch.size() >= batchSize) {
                    shouldFlush = true;
                }
            }
            
            if (shouldFlush) {
                flushBatches();
            }
            
            logger.debug("Processed issue: {} from project: {}", issue.getKey(), projectKey);
            
        } catch (Exception e) {
            logger.error("Failed to process issue: {} from project: {}", issue.getKey(), projectKey, e);
            checkpointService.recordError(projectKey);
        }
    }
    
    /**
     * Flush batched data to files
     */
    private void flushBatches() {
        try {
            // Flush raw data
            synchronized (rawIssueBatch) {
                if (!rawIssueBatch.isEmpty()) {
                    appendRawDataToFile(rawIssueBatch);
                    logger.debug("Flushed {} raw issues to file", rawIssueBatch.size());
                    rawIssueBatch.clear();
                }
            }
            
            // Flush transformed data
            synchronized (transformedBatch) {
                if (!transformedBatch.isEmpty()) {
                    appendTransformedDataToFile(transformedBatch);
                    logger.debug("Flushed {} transformed issues to file", transformedBatch.size());
                    transformedBatch.clear();
                }
            }
            
            // Force sync checkpoint
            checkpointService.forceSync();
            
        } catch (IOException e) {
            logger.error("Failed to flush data batches", e);
        }
    }
    
    /**
     * Setup output files (create or append based on resume)
     */
    private void setupOutputFiles(ScrapingCheckpoint checkpoint) throws IOException {
        // Record output files in checkpoint
        checkpointService.addOutputFile("raw", rawDataFile.toString());
        checkpointService.addOutputFile("transformed", transformedDataFile.toString());
        
        // Create files if they don't exist or if starting fresh
        if (checkpoint.getTotalIssuesProcessed() == 0) {
            // Starting fresh - create new files
            Files.deleteIfExists(rawDataFile);
            Files.deleteIfExists(transformedDataFile);
            
            Files.createFile(rawDataFile);
            Files.createFile(transformedDataFile);
            
            logger.info("Created new output files");
        } else {
            // Resuming - files should already exist
            if (!Files.exists(rawDataFile) || !Files.exists(transformedDataFile)) {
                logger.warn("Resume mode but output files don't exist, creating new ones");
                Files.createFile(rawDataFile);
                Files.createFile(transformedDataFile);
            } else {
                logger.info("Resuming - appending to existing output files");
            }
        }
    }
    
    /**
     * Append raw issues to file
     */
    private void appendRawDataToFile(List<JiraIssue> issues) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(
                rawDataFile, StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
            
            for (JiraIssue issue : issues) {
                String json = objectMapper.writeValueAsString(issue);
                writer.write(json);
                writer.newLine();
            }
        }
    }
    
    /**
     * Append transformed data to JSONL file
     */
    private void appendTransformedDataToFile(List<LLMTrainingData> data) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(
                transformedDataFile, StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
            
            for (LLMTrainingData trainingData : data) {
                String json = objectMapper.writeValueAsString(trainingData);
                writer.write(json);
                writer.newLine();
            }
        }
    }
    
    /**
     * Print final scraping statistics
     */
    private void printFinalStatistics() {
        ScrapingCheckpoint checkpoint = checkpointService.getCurrentCheckpoint();
        
        logger.info("=== SCRAPING COMPLETED ===");
        logger.info("Session ID: {}", checkpoint.getSessionId());
        logger.info("Total Projects: {}", checkpoint.getTotalProjects());
        logger.info("Completed Projects: {}", checkpoint.getCompletedProjects());
        logger.info("Total Issues Processed: {}", totalIssuesProcessed.get());
        logger.info("Total Issues Transformed: {}", totalIssuesTransformed.get());
        logger.info("Errors Encountered: {}", checkpoint.getErrorsEncountered());
        logger.info("Duration: {} minutes", 
                   java.time.Duration.between(checkpoint.getStartedAt(), LocalDateTime.now()).toMinutes());
        logger.info("Raw Data File: {}", rawDataFile);
        logger.info("Transformed Data File: {}", transformedDataFile);
        logger.info("==========================");
    }
    
    /**
     * Clean up resources
     */
    public void close() {
        logger.info("Closing JiraScrapingService...");
        
        try {
            // Flush any remaining data
            flushBatches();
        } catch (Exception e) {
            logger.warn("Error flushing final batches", e);
        }
        
        // Close services
        if (jiraService != null) {
            jiraService.close();
        }
        
        logger.info("JiraScrapingService closed");
    }
    
    /**
     * Container for scraping statistics
     */
    public static class ScrapingStatistics {
        private final ScrapingCheckpoint checkpoint;
        private final long totalIssuesProcessed;
        private final long totalIssuesTransformed;
        private final io.github.resilience4j.circuitbreaker.CircuitBreaker.Metrics circuitBreakerMetrics;
        private final io.github.resilience4j.retry.Retry.Metrics retryMetrics;
        
        public ScrapingStatistics(ScrapingCheckpoint checkpoint, 
                                long totalIssuesProcessed, 
                                long totalIssuesTransformed,
                                io.github.resilience4j.circuitbreaker.CircuitBreaker.Metrics circuitBreakerMetrics,
                                io.github.resilience4j.retry.Retry.Metrics retryMetrics) {
            this.checkpoint = checkpoint;
            this.totalIssuesProcessed = totalIssuesProcessed;
            this.totalIssuesTransformed = totalIssuesTransformed;
            this.circuitBreakerMetrics = circuitBreakerMetrics;
            this.retryMetrics = retryMetrics;
        }
        
        // Getters
        public ScrapingCheckpoint getCheckpoint() { return checkpoint; }
        public long getTotalIssuesProcessed() { return totalIssuesProcessed; }
        public long getTotalIssuesTransformed() { return totalIssuesTransformed; }
        public io.github.resilience4j.circuitbreaker.CircuitBreaker.Metrics getCircuitBreakerMetrics() { return circuitBreakerMetrics; }
        public io.github.resilience4j.retry.Retry.Metrics getRetryMetrics() { return retryMetrics; }
        
        @Override
        public String toString() {
            return String.format("ScrapingStatistics{processed=%d, transformed=%d, progress=%.1f%%, status=%s}", 
                               totalIssuesProcessed, totalIssuesTransformed, 
                               checkpoint != null ? checkpoint.getOverallProgressPercentage() : 0.0,
                               checkpoint != null ? checkpoint.getStatus() : "UNKNOWN");
        }
    }
    
    /**
     * Custom exception for scraping operations
     */
    public static class ScrapingException extends Exception {
        public ScrapingException(String message) {
            super(message);
        }
        
        public ScrapingException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
