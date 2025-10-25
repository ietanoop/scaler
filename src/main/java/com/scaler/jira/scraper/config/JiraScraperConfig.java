package com.scaler.jira.scraper.config;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * Main configuration class for the Jira Scraper application.
 * Maps to the application.yml configuration file.
 */
public class JiraScraperConfig {
    
    @JsonProperty("jira")
    private JiraConfig jira;
    
    @JsonProperty("scraping")
    private ScrapingConfig scraping;
    
    @JsonProperty("resilience")
    private ResilienceConfig resilience;
    
    @JsonProperty("logging")
    private LoggingConfig logging;
    
    // Getters and setters
    public JiraConfig getJira() { return jira; }
    public void setJira(JiraConfig jira) { this.jira = jira; }
    
    public ScrapingConfig getScraping() { return scraping; }
    public void setScraping(ScrapingConfig scraping) { this.scraping = scraping; }
    
    public ResilienceConfig getResilience() { return resilience; }
    public void setResilience(ResilienceConfig resilience) { this.resilience = resilience; }
    
    public LoggingConfig getLogging() { return logging; }
    public void setLogging(LoggingConfig logging) { this.logging = logging; }
    
    /**
     * Jira-specific configuration
     */
    public static class JiraConfig {
        @JsonProperty("baseUrl")
        private String baseUrl;
        
        @JsonProperty("projects")
        private List<String> projects;
        
        @JsonProperty("api")
        private ApiConfig api;
        
        @JsonProperty("rateLimit")
        private RateLimitConfig rateLimit;
        
        // Getters and setters
        public String getBaseUrl() { return baseUrl; }
        public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
        
        public List<String> getProjects() { return projects; }
        public void setProjects(List<String> projects) { this.projects = projects; }
        
        public ApiConfig getApi() { return api; }
        public void setApi(ApiConfig api) { this.api = api; }
        
        public RateLimitConfig getRateLimit() { return rateLimit; }
        public void setRateLimit(RateLimitConfig rateLimit) { this.rateLimit = rateLimit; }
    }
    
    /**
     * API endpoint configuration
     */
    public static class ApiConfig {
        @JsonProperty("searchEndpoint")
        private String searchEndpoint;
        
        @JsonProperty("issueEndpoint")
        private String issueEndpoint;
        
        @JsonProperty("maxResults")
        private int maxResults;
        
        @JsonProperty("fields")
        private String fields;
        
        // Getters and setters
        public String getSearchEndpoint() { return searchEndpoint; }
        public void setSearchEndpoint(String searchEndpoint) { this.searchEndpoint = searchEndpoint; }
        
        public String getIssueEndpoint() { return issueEndpoint; }
        public void setIssueEndpoint(String issueEndpoint) { this.issueEndpoint = issueEndpoint; }
        
        public int getMaxResults() { return maxResults; }
        public void setMaxResults(int maxResults) { this.maxResults = maxResults; }
        
        public String getFields() { return fields; }
        public void setFields(String fields) { this.fields = fields; }
    }
    
    /**
     * Rate limiting configuration
     */
    public static class RateLimitConfig {
        @JsonProperty("requestsPerSecond")
        private double requestsPerSecond;
        
        @JsonProperty("burstCapacity")
        private int burstCapacity;
        
        // Getters and setters
        public double getRequestsPerSecond() { return requestsPerSecond; }
        public void setRequestsPerSecond(double requestsPerSecond) { this.requestsPerSecond = requestsPerSecond; }
        
        public int getBurstCapacity() { return burstCapacity; }
        public void setBurstCapacity(int burstCapacity) { this.burstCapacity = burstCapacity; }
    }
    
    /**
     * Scraping configuration
     */
    public static class ScrapingConfig {
        @JsonProperty("output")
        private OutputConfig output;
        
        @JsonProperty("batch")
        private BatchConfig batch;
        
        @JsonProperty("resume")
        private ResumeConfig resume;
        
        // Getters and setters
        public OutputConfig getOutput() { return output; }
        public void setOutput(OutputConfig output) { this.output = output; }
        
        public BatchConfig getBatch() { return batch; }
        public void setBatch(BatchConfig batch) { this.batch = batch; }
        
        public ResumeConfig getResume() { return resume; }
        public void setResume(ResumeConfig resume) { this.resume = resume; }
    }
    
    /**
     * Output configuration
     */
    public static class OutputConfig {
        @JsonProperty("directory")
        private String directory;
        
        @JsonProperty("rawDataFile")
        private String rawDataFile;
        
        @JsonProperty("transformedDataFile")
        private String transformedDataFile;
        
        @JsonProperty("checkpointFile")
        private String checkpointFile;
        
        // Getters and setters
        public String getDirectory() { return directory; }
        public void setDirectory(String directory) { this.directory = directory; }
        
        public String getRawDataFile() { return rawDataFile; }
        public void setRawDataFile(String rawDataFile) { this.rawDataFile = rawDataFile; }
        
        public String getTransformedDataFile() { return transformedDataFile; }
        public void setTransformedDataFile(String transformedDataFile) { this.transformedDataFile = transformedDataFile; }
        
        public String getCheckpointFile() { return checkpointFile; }
        public void setCheckpointFile(String checkpointFile) { this.checkpointFile = checkpointFile; }
    }
    
    /**
     * Batch processing configuration
     */
    public static class BatchConfig {
        @JsonProperty("size")
        private int size;
        
        @JsonProperty("flushInterval")
        private int flushInterval;
        
        // Getters and setters
        public int getSize() { return size; }
        public void setSize(int size) { this.size = size; }
        
        public int getFlushInterval() { return flushInterval; }
        public void setFlushInterval(int flushInterval) { this.flushInterval = flushInterval; }
    }
    
    /**
     * Resume configuration
     */
    public static class ResumeConfig {
        @JsonProperty("enabled")
        private boolean enabled;
        
        @JsonProperty("saveInterval")
        private int saveInterval;
        
        // Getters and setters
        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
        
        public int getSaveInterval() { return saveInterval; }
        public void setSaveInterval(int saveInterval) { this.saveInterval = saveInterval; }
    }
    
    /**
     * Resilience configuration
     */
    public static class ResilienceConfig {
        @JsonProperty("retry")
        private RetryConfig retry;
        
        @JsonProperty("circuitBreaker")
        private CircuitBreakerConfig circuitBreaker;
        
        // Getters and setters
        public RetryConfig getRetry() { return retry; }
        public void setRetry(RetryConfig retry) { this.retry = retry; }
        
        public CircuitBreakerConfig getCircuitBreaker() { return circuitBreaker; }
        public void setCircuitBreaker(CircuitBreakerConfig circuitBreaker) { this.circuitBreaker = circuitBreaker; }
    }
    
    /**
     * Retry configuration
     */
    public static class RetryConfig {
        @JsonProperty("maxAttempts")
        private int maxAttempts;
        
        @JsonProperty("waitDuration")
        private long waitDuration;
        
        @JsonProperty("exponentialBackoffMultiplier")
        private double exponentialBackoffMultiplier;
        
        // Getters and setters
        public int getMaxAttempts() { return maxAttempts; }
        public void setMaxAttempts(int maxAttempts) { this.maxAttempts = maxAttempts; }
        
        public long getWaitDuration() { return waitDuration; }
        public void setWaitDuration(long waitDuration) { this.waitDuration = waitDuration; }
        
        public double getExponentialBackoffMultiplier() { return exponentialBackoffMultiplier; }
        public void setExponentialBackoffMultiplier(double exponentialBackoffMultiplier) { 
            this.exponentialBackoffMultiplier = exponentialBackoffMultiplier; 
        }
    }
    
    /**
     * Circuit breaker configuration
     */
    public static class CircuitBreakerConfig {
        @JsonProperty("failureRateThreshold")
        private float failureRateThreshold;
        
        @JsonProperty("waitDurationInOpenState")
        private long waitDurationInOpenState;
        
        @JsonProperty("slidingWindowSize")
        private int slidingWindowSize;
        
        @JsonProperty("minimumNumberOfCalls")
        private int minimumNumberOfCalls;
        
        // Getters and setters
        public float getFailureRateThreshold() { return failureRateThreshold; }
        public void setFailureRateThreshold(float failureRateThreshold) { this.failureRateThreshold = failureRateThreshold; }
        
        public long getWaitDurationInOpenState() { return waitDurationInOpenState; }
        public void setWaitDurationInOpenState(long waitDurationInOpenState) { this.waitDurationInOpenState = waitDurationInOpenState; }
        
        public int getSlidingWindowSize() { return slidingWindowSize; }
        public void setSlidingWindowSize(int slidingWindowSize) { this.slidingWindowSize = slidingWindowSize; }
        
        public int getMinimumNumberOfCalls() { return minimumNumberOfCalls; }
        public void setMinimumNumberOfCalls(int minimumNumberOfCalls) { this.minimumNumberOfCalls = minimumNumberOfCalls; }
    }
    
    /**
     * Logging configuration (for reference, actual logging configured in logback)
     */
    public static class LoggingConfig {
        @JsonProperty("level")
        private LogLevelConfig level;
        
        @JsonProperty("pattern")
        private LogPatternConfig pattern;
        
        @JsonProperty("file")
        private LogFileConfig file;
        
        // Getters and setters
        public LogLevelConfig getLevel() { return level; }
        public void setLevel(LogLevelConfig level) { this.level = level; }
        
        public LogPatternConfig getPattern() { return pattern; }
        public void setPattern(LogPatternConfig pattern) { this.pattern = pattern; }
        
        public LogFileConfig getFile() { return file; }
        public void setFile(LogFileConfig file) { this.file = file; }
    }
    
    public static class LogLevelConfig {
        @JsonProperty("com.scaler.jira.scraper")
        private String scraperLevel;
        
        @JsonProperty("okhttp3")
        private String okhttpLevel;
        
        @JsonProperty("io.github.resilience4j")
        private String resilienceLevel;
        
        // Getters and setters
        public String getScraperLevel() { return scraperLevel; }
        public void setScraperLevel(String scraperLevel) { this.scraperLevel = scraperLevel; }
        
        public String getOkhttpLevel() { return okhttpLevel; }
        public void setOkhttpLevel(String okhttpLevel) { this.okhttpLevel = okhttpLevel; }
        
        public String getResilienceLevel() { return resilienceLevel; }
        public void setResilienceLevel(String resilienceLevel) { this.resilienceLevel = resilienceLevel; }
    }
    
    public static class LogPatternConfig {
        @JsonProperty("console")
        private String console;
        
        // Getters and setters
        public String getConsole() { return console; }
        public void setConsole(String console) { this.console = console; }
    }
    
    public static class LogFileConfig {
        @JsonProperty("name")
        private String name;
        
        @JsonProperty("max-size")
        private String maxSize;
        
        @JsonProperty("max-history")
        private int maxHistory;
        
        // Getters and setters
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        
        public String getMaxSize() { return maxSize; }
        public void setMaxSize(String maxSize) { this.maxSize = maxSize; }
        
        public int getMaxHistory() { return maxHistory; }
        public void setMaxHistory(int maxHistory) { this.maxHistory = maxHistory; }
    }
}
