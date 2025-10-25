package com.scaler.jira.scraper.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.scaler.jira.scraper.config.JiraScraperConfig;
import com.scaler.jira.scraper.model.ScrapingCheckpoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * Service responsible for managing scraping checkpoints to enable resumable execution.
 * Provides thread-safe checkpoint persistence and recovery functionality.
 */
public class CheckpointService {
    
    private static final Logger logger = LoggerFactory.getLogger(CheckpointService.class);
    
    private final ObjectMapper objectMapper;
    private final Path checkpointFilePath;
    private final Path backupCheckpointFilePath;
    private final ReadWriteLock lock;
    private final int saveInterval;
    
    private ScrapingCheckpoint currentCheckpoint;
    private int operationsSinceLastSave;
    
    public CheckpointService(JiraScraperConfig.ScrapingConfig scrapingConfig) {
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        
        // Initialize file paths
        String outputDir = scrapingConfig.getOutput().getDirectory();
        String checkpointFileName = scrapingConfig.getOutput().getCheckpointFile();
        
        this.checkpointFilePath = Paths.get(outputDir, checkpointFileName);
        this.backupCheckpointFilePath = Paths.get(outputDir, checkpointFileName + ".backup");
        
        // Create output directory if it doesn't exist
        try {
            Files.createDirectories(this.checkpointFilePath.getParent());
        } catch (IOException e) {
            logger.error("Failed to create checkpoint directory", e);
        }
        
        this.lock = new ReentrantReadWriteLock();
        this.saveInterval = scrapingConfig.getResume().getSaveInterval();
        this.operationsSinceLastSave = 0;
        
        logger.info("CheckpointService initialized - file: {}, save interval: {}", 
                   checkpointFilePath, saveInterval);
    }
    
    /**
     * Initialize a new scraping session or resume from existing checkpoint
     * 
     * @param configHash Hash of the configuration to detect changes
     * @return Checkpoint to resume from, or new checkpoint if none exists
     * @throws CheckpointException if checkpoint operations fail
     */
    public ScrapingCheckpoint initializeOrResumeSession(String configHash) throws CheckpointException {
        lock.writeLock().lock();
        try {
            ScrapingCheckpoint existingCheckpoint = loadCheckpoint();
            
            if (existingCheckpoint != null && canResumeFromCheckpoint(existingCheckpoint, configHash)) {
                logger.info("Resuming from existing checkpoint: {}", existingCheckpoint.getSessionId());
                this.currentCheckpoint = existingCheckpoint;
                this.currentCheckpoint.setStatus(ScrapingCheckpoint.ScrapingStatus.IN_PROGRESS);
                saveCheckpoint(); // Update status
                return this.currentCheckpoint;
            } else {
                if (existingCheckpoint != null) {
                    logger.warn("Cannot resume from existing checkpoint due to configuration changes or invalid state");
                }
                
                logger.info("Starting new scraping session");
                this.currentCheckpoint = new ScrapingCheckpoint();
                this.currentCheckpoint.setConfigurationHash(configHash);
                this.currentCheckpoint.setStatus(ScrapingCheckpoint.ScrapingStatus.IN_PROGRESS);
                saveCheckpoint();
                return this.currentCheckpoint;
            }
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    /**
     * Update checkpoint with progress information
     * 
     * @param projectKey Project being processed
     * @param issueKey Issue that was processed
     * @param startAt Current pagination position
     */
    public void updateProgress(String projectKey, String issueKey, int startAt) {
        lock.writeLock().lock();
        try {
            if (currentCheckpoint != null) {
                currentCheckpoint.updateProgress(projectKey, issueKey, startAt);
                operationsSinceLastSave++;
                
                // Auto-save based on interval
                if (operationsSinceLastSave >= saveInterval) {
                    saveCheckpoint();
                    operationsSinceLastSave = 0;
                }
            }
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    /**
     * Mark a project as completed
     * 
     * @param projectKey Project that was completed
     */
    public void completeProject(String projectKey) {
        lock.writeLock().lock();
        try {
            if (currentCheckpoint != null) {
                currentCheckpoint.completeProject(projectKey);
                saveCheckpoint(); // Always save on project completion
            }
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    /**
     * Record an error for a project
     * 
     * @param projectKey Project where error occurred
     */
    public void recordError(String projectKey) {
        lock.writeLock().lock();
        try {
            if (currentCheckpoint != null) {
                currentCheckpoint.incrementError(projectKey);
                // Don't auto-save on errors to avoid excessive I/O
            }
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    /**
     * Set project information in checkpoint
     * 
     * @param totalProjects Total number of projects to process
     * @param currentProject Current project being processed
     */
    public void setProjectInfo(int totalProjects, String currentProject) {
        lock.writeLock().lock();
        try {
            if (currentCheckpoint != null) {
                currentCheckpoint.setTotalProjects(totalProjects);
                currentCheckpoint.setCurrentProject(currentProject);
                saveCheckpoint();
            }
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    /**
     * Set total issues for a project
     * 
     * @param projectKey Project key
     * @param totalIssues Total number of issues in the project
     */
    public void setProjectTotalIssues(String projectKey, int totalIssues) {
        lock.writeLock().lock();
        try {
            if (currentCheckpoint != null) {
                ScrapingCheckpoint.ProjectProgress progress = 
                    currentCheckpoint.getProjectProgress().computeIfAbsent(projectKey, 
                        ScrapingCheckpoint.ProjectProgress::new);
                progress.setTotalIssues(totalIssues);
                saveCheckpoint();
            }
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    /**
     * Mark scraping as completed successfully
     */
    public void markCompleted() {
        lock.writeLock().lock();
        try {
            if (currentCheckpoint != null) {
                currentCheckpoint.setStatus(ScrapingCheckpoint.ScrapingStatus.COMPLETED);
                saveCheckpoint();
                logger.info("Scraping session completed: {}", currentCheckpoint.getSessionId());
            }
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    /**
     * Mark scraping as failed
     */
    public void markFailed() {
        lock.writeLock().lock();
        try {
            if (currentCheckpoint != null) {
                currentCheckpoint.setStatus(ScrapingCheckpoint.ScrapingStatus.FAILED);
                saveCheckpoint();
                logger.error("Scraping session failed: {}", currentCheckpoint.getSessionId());
            }
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    /**
     * Get current checkpoint (read-only)
     * 
     * @return Current checkpoint snapshot
     */
    public ScrapingCheckpoint getCurrentCheckpoint() {
        lock.readLock().lock();
        try {
            return currentCheckpoint;
        } finally {
            lock.readLock().unlock();
        }
    }
    
    /**
     * Force save current checkpoint
     */
    public void forceSync() {
        lock.writeLock().lock();
        try {
            saveCheckpoint();
            operationsSinceLastSave = 0;
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    /**
     * Add output file tracking
     * 
     * @param fileType Type of output file (e.g., "raw", "transformed")
     * @param filePath Path to the output file
     */
    public void addOutputFile(String fileType, String filePath) {
        lock.writeLock().lock();
        try {
            if (currentCheckpoint != null) {
                currentCheckpoint.getOutputFiles().put(fileType, filePath);
                // Don't auto-save for file tracking to avoid excessive I/O
            }
        } finally {
            lock.writeLock().unlock();
        }
    }
    
    /**
     * Save checkpoint to disk with backup
     */
    private void saveCheckpoint() throws CheckpointException {
        if (currentCheckpoint == null) {
            return;
        }
        
        try {
            // Create backup of existing checkpoint
            if (Files.exists(checkpointFilePath)) {
                Files.copy(checkpointFilePath, backupCheckpointFilePath, StandardCopyOption.REPLACE_EXISTING);
            }
            
            // Write new checkpoint
            objectMapper.writeValue(checkpointFilePath.toFile(), currentCheckpoint);
            
            logger.debug("Checkpoint saved: {}", currentCheckpoint.getSessionId());
            
        } catch (IOException e) {
            logger.error("Failed to save checkpoint", e);
            throw new CheckpointException("Failed to save checkpoint", e);
        }
    }
    
    /**
     * Load checkpoint from disk
     */
    private ScrapingCheckpoint loadCheckpoint() {
        if (!Files.exists(checkpointFilePath)) {
            logger.debug("No existing checkpoint found");
            return null;
        }
        
        try {
            ScrapingCheckpoint checkpoint = objectMapper.readValue(
                checkpointFilePath.toFile(), ScrapingCheckpoint.class);
            
            logger.info("Loaded checkpoint: {} (started: {}, status: {})", 
                       checkpoint.getSessionId(), 
                       checkpoint.getStartedAt(), 
                       checkpoint.getStatus());
            
            return checkpoint;
            
        } catch (IOException e) {
            logger.error("Failed to load checkpoint, attempting backup", e);
            return loadBackupCheckpoint();
        }
    }
    
    /**
     * Load checkpoint from backup file
     */
    private ScrapingCheckpoint loadBackupCheckpoint() {
        if (!Files.exists(backupCheckpointFilePath)) {
            logger.warn("No backup checkpoint found");
            return null;
        }
        
        try {
            ScrapingCheckpoint checkpoint = objectMapper.readValue(
                backupCheckpointFilePath.toFile(), ScrapingCheckpoint.class);
            
            logger.warn("Loaded checkpoint from backup: {}", checkpoint.getSessionId());
            return checkpoint;
            
        } catch (IOException e) {
            logger.error("Failed to load backup checkpoint", e);
            return null;
        }
    }
    
    /**
     * Check if we can resume from an existing checkpoint
     */
    private boolean canResumeFromCheckpoint(ScrapingCheckpoint checkpoint, String configHash) {
        // Check if configuration has changed
        if (!configHash.equals(checkpoint.getConfigurationHash())) {
            logger.warn("Configuration has changed since checkpoint was created");
            return false;
        }
        
        // Check if checkpoint is in a resumable state
        ScrapingCheckpoint.ScrapingStatus status = checkpoint.getStatus();
        if (status == ScrapingCheckpoint.ScrapingStatus.COMPLETED ||
            status == ScrapingCheckpoint.ScrapingStatus.CANCELLED) {
            logger.warn("Cannot resume from checkpoint with status: {}", status);
            return false;
        }
        
        // Check if checkpoint is not too old (24 hours)
        if (checkpoint.getLastUpdated().isBefore(LocalDateTime.now().minusHours(24))) {
            logger.warn("Checkpoint is too old to resume from (over 24 hours)");
            return false;
        }
        
        return true;
    }
    
    /**
     * Generate configuration hash for change detection
     * 
     * @param config Configuration object
     * @return MD5 hash of configuration
     */
    public static String generateConfigurationHash(JiraScraperConfig config) {
        try {
            ObjectMapper mapper = new ObjectMapper();
            String configJson = mapper.writeValueAsString(config);
            
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] hash = md.digest(configJson.getBytes());
            
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            
            return hexString.toString();
            
        } catch (Exception e) {
            logger.warn("Failed to generate configuration hash", e);
            return String.valueOf(System.currentTimeMillis());
        }
    }
    
    /**
     * Clean up old checkpoint files
     */
    public void cleanup() {
        try {
            if (Files.exists(checkpointFilePath)) {
                Files.delete(checkpointFilePath);
            }
            if (Files.exists(backupCheckpointFilePath)) {
                Files.delete(backupCheckpointFilePath);
            }
            logger.info("Cleanup completed - checkpoint files removed");
        } catch (IOException e) {
            logger.warn("Failed to cleanup checkpoint files", e);
        }
    }
    
    /**
     * Custom exception for checkpoint operations
     */
    public static class CheckpointException extends RuntimeException {
        public CheckpointException(String message) {
            super(message);
        }
        
        public CheckpointException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
