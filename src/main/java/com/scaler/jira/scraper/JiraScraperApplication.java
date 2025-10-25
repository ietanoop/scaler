package com.scaler.jira.scraper;

import com.scaler.jira.scraper.config.ConfigurationLoader;
import com.scaler.jira.scraper.config.JiraScraperConfig;
import com.scaler.jira.scraper.service.JiraScrapingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.io.File;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Main application class for the Jira Scraper.
 * Provides command-line interface for scraping operations.
 */
@Command(
    name = "jira-scraper",
    description = "Apache Jira Web Scraper for LLM Training Data",
    version = "1.0.0",
    mixinStandardHelpOptions = true,
    subcommands = {
        JiraScraperApplication.ScrapeCommand.class,
        JiraScraperApplication.StatusCommand.class,
        JiraScraperApplication.ValidateCommand.class
    }
)
public class JiraScraperApplication implements Callable<Integer> {
    
    private static final Logger logger = LoggerFactory.getLogger(JiraScraperApplication.class);
    
    public static void main(String[] args) {
        // Set up shutdown hook for graceful cleanup
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            logger.info("Application shutdown requested");
        }));
        
        int exitCode = new CommandLine(new JiraScraperApplication()).execute(args);
        System.exit(exitCode);
    }
    
    @Override
    public Integer call() {
        System.out.println("Jira Scraper v1.0.0");
        System.out.println("Use --help to see available commands");
        return 0;
    }
    
    /**
     * Main scraping command
     */
    @Command(
        name = "scrape",
        description = "Start scraping Jira issues",
        mixinStandardHelpOptions = true
    )
    static class ScrapeCommand implements Callable<Integer> {
        
        @Option(names = {"-c", "--config"}, 
                description = "Configuration file path (default: application.yml)")
        private File configFile;
        
        @Option(names = {"-p", "--projects"}, 
                description = "Comma-separated list of project keys to scrape (overrides config)")
        private String projects;
        
        @Option(names = {"--resume"}, 
                description = "Resume from last checkpoint (default: true)")
        private Boolean resume = true;
        
        @Option(names = {"--dry-run"}, 
                description = "Validate configuration without actually scraping")
        private boolean dryRun = false;
        
        @Option(names = {"-o", "--output"}, 
                description = "Output directory (overrides config)")
        private File outputDir;
        
        @Option(names = {"--progress"}, 
                description = "Show progress updates every N seconds (default: 30)")
        private int progressInterval = 30;
        
        @Override
        public Integer call() {
            logger.info("Starting Jira scraping command");
            
            try {
                // Load configuration
                JiraScraperConfig config = loadConfiguration();
                if (config == null) {
                    return 1;
                }
                
                // Apply command line overrides
                applyCommandLineOverrides(config);
                
                if (dryRun) {
                    System.out.println("✓ Configuration validated successfully");
                    System.out.println("✓ Output directory: " + config.getScraping().getOutput().getDirectory());
                    System.out.println("✓ Projects to scrape: " + config.getJira().getProjects());
                    System.out.println("Dry run completed - no data was scraped");
                    return 0;
                }
                
                // Initialize scraping service
                JiraScrapingService scrapingService = new JiraScrapingService(config);
                
                // Set up progress monitoring
                ScheduledExecutorService progressExecutor = null;
                if (progressInterval > 0) {
                    progressExecutor = setupProgressMonitoring(scrapingService, progressInterval);
                }
                
                // Set up shutdown hook for graceful stop
                Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                    logger.info("Shutdown signal received, stopping scraping...");
                    scrapingService.stopScraping();
                }));
                
                try {
                    // Start scraping
                    System.out.println("Starting Jira scraping process...");
                    System.out.println("Press Ctrl+C to stop gracefully");
                    
                    scrapingService.startScraping();
                    
                    System.out.println("✓ Scraping completed successfully");
                    return 0;
                    
                } finally {
                    // Cleanup
                    if (progressExecutor != null) {
                        progressExecutor.shutdown();
                    }
                    scrapingService.close();
                }
                
            } catch (Exception e) {
                logger.error("Scraping failed", e);
                System.err.println("✗ Scraping failed: " + e.getMessage());
                return 1;
            }
        }
        
        private JiraScraperConfig loadConfiguration() {
            try {
                ConfigurationLoader loader = new ConfigurationLoader();
                
                if (configFile != null) {
                    return loader.loadConfigurationFromPath(configFile.getAbsolutePath());
                } else {
                    return loader.loadConfiguration();
                }
                
            } catch (ConfigurationLoader.ConfigurationException e) {
                logger.error("Failed to load configuration", e);
                System.err.println("✗ Configuration error: " + e.getMessage());
                return null;
            }
        }
        
        private void applyCommandLineOverrides(JiraScraperConfig config) {
            // Override projects if specified
            if (projects != null && !projects.trim().isEmpty()) {
                String[] projectArray = projects.split(",");
                for (int i = 0; i < projectArray.length; i++) {
                    projectArray[i] = projectArray[i].trim().toUpperCase();
                }
                config.getJira().setProjects(java.util.Arrays.asList(projectArray));
                logger.info("Overriding projects from command line: {}", java.util.Arrays.toString(projectArray));
            }
            
            // Override output directory if specified
            if (outputDir != null) {
                config.getScraping().getOutput().setDirectory(outputDir.getAbsolutePath());
                logger.info("Overriding output directory from command line: {}", outputDir.getAbsolutePath());
            }
            
            // Override resume setting
            config.getScraping().getResume().setEnabled(resume);
        }
        
        private ScheduledExecutorService setupProgressMonitoring(JiraScrapingService scrapingService, int intervalSeconds) {
            ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "progress-monitor");
                t.setDaemon(true);
                return t;
            });
            
            executor.scheduleAtFixedRate(() -> {
                if (scrapingService.isRunning()) {
                    try {
                        JiraScrapingService.ScrapingStatistics stats = scrapingService.getStatistics();
                        printProgressUpdate(stats);
                    } catch (Exception e) {
                        logger.debug("Error getting progress stats", e);
                    }
                }
            }, intervalSeconds, intervalSeconds, TimeUnit.SECONDS);
            
            return executor;
        }
        
        private void printProgressUpdate(JiraScrapingService.ScrapingStatistics stats) {
            String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"));
            
            System.out.printf("[%s] Progress: %.1f%% | Processed: %d | Transformed: %d | Status: %s%n",
                timestamp,
                stats.getCheckpoint() != null ? stats.getCheckpoint().getOverallProgressPercentage() : 0.0,
                stats.getTotalIssuesProcessed(),
                stats.getTotalIssuesTransformed(),
                stats.getCheckpoint() != null ? stats.getCheckpoint().getStatus() : "UNKNOWN"
            );
        }
    }
    
    /**
     * Status checking command
     */
    @Command(
        name = "status",
        description = "Check status of current or previous scraping sessions",
        mixinStandardHelpOptions = true
    )
    static class StatusCommand implements Callable<Integer> {
        
        @Option(names = {"-c", "--config"}, 
                description = "Configuration file path (default: application.yml)")
        private File configFile;
        
        @Option(names = {"--detailed"}, 
                description = "Show detailed project-by-project status")
        private boolean detailed = false;
        
        @Override
        public Integer call() {
            try {
                // Load configuration to get checkpoint file location
                ConfigurationLoader loader = new ConfigurationLoader();
                JiraScraperConfig config;
                
                if (configFile != null) {
                    config = loader.loadConfigurationFromPath(configFile.getAbsolutePath());
                } else {
                    config = loader.loadConfiguration();
                }
                
                // Try to load checkpoint
                com.scaler.jira.scraper.service.CheckpointService checkpointService = 
                    new com.scaler.jira.scraper.service.CheckpointService(config.getScraping());
                
                // This is a bit of a hack since CheckpointService doesn't have a public loadCheckpoint method
                // In a real implementation, we'd add a public method for this
                System.out.println("Checkpoint status checking not fully implemented in this demo");
                System.out.println("Check the checkpoint file directly at: " + 
                    config.getScraping().getOutput().getDirectory() + "/" + 
                    config.getScraping().getOutput().getCheckpointFile());
                
                return 0;
                
            } catch (Exception e) {
                logger.error("Failed to check status", e);
                System.err.println("✗ Status check failed: " + e.getMessage());
                return 1;
            }
        }
    }
    
    /**
     * Configuration validation command
     */
    @Command(
        name = "validate",
        description = "Validate configuration file",
        mixinStandardHelpOptions = true
    )
    static class ValidateCommand implements Callable<Integer> {
        
        @Parameters(paramLabel = "CONFIG_FILE", 
                   description = "Configuration file to validate")
        private File configFile;
        
        @Override
        public Integer call() {
            try {
                System.out.println("Validating configuration: " + configFile.getAbsolutePath());
                
                ConfigurationLoader loader = new ConfigurationLoader();
                JiraScraperConfig config = loader.loadConfigurationFromPath(configFile.getAbsolutePath());
                
                // Print configuration summary
                System.out.println("✓ Configuration loaded successfully");
                System.out.println();
                System.out.println("Configuration Summary:");
                System.out.println("  Jira Base URL: " + config.getJira().getBaseUrl());
                System.out.println("  Projects: " + config.getJira().getProjects());
                System.out.println("  Output Directory: " + config.getScraping().getOutput().getDirectory());
                System.out.println("  Rate Limit: " + config.getJira().getRateLimit().getRequestsPerSecond() + " req/sec");
                System.out.println("  Batch Size: " + config.getScraping().getBatch().getSize());
                System.out.println("  Resume Enabled: " + config.getScraping().getResume().isEnabled());
                
                return 0;
                
            } catch (ConfigurationLoader.ConfigurationException e) {
                System.err.println("✗ Configuration validation failed: " + e.getMessage());
                return 1;
            } catch (Exception e) {
                System.err.println("✗ Unexpected error: " + e.getMessage());
                return 1;
            }
        }
    }
}
