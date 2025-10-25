package com.scaler.jira.scraper.service;

import com.scaler.jira.scraper.client.JiraApiClient;
import com.scaler.jira.scraper.config.JiraScraperConfig;
import com.scaler.jira.scraper.model.JiraIssue;
import com.scaler.jira.scraper.model.JiraSearchResult;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import io.github.resilience4j.decorators.Decorators;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * Resilient wrapper service for JiraApiClient that adds retry logic, 
 * circuit breaker functionality, and comprehensive error handling.
 */
public class ResilientJiraService {
    
    private static final Logger logger = LoggerFactory.getLogger(ResilientJiraService.class);
    
    private final JiraApiClient jiraApiClient;
    private final Retry retry;
    private final CircuitBreaker circuitBreaker;
    private final JiraScraperConfig.ResilienceConfig resilienceConfig;
    
    public ResilientJiraService(JiraApiClient jiraApiClient, JiraScraperConfig.ResilienceConfig resilienceConfig) {
        this.jiraApiClient = jiraApiClient;
        this.resilienceConfig = resilienceConfig;
        
        // Initialize retry mechanism
        this.retry = createRetry(resilienceConfig.getRetry());
        
        // Initialize circuit breaker
        this.circuitBreaker = createCircuitBreaker(resilienceConfig.getCircuitBreaker());
        
        // Add event listeners for monitoring
        addEventListeners();
        
        logger.info("ResilientJiraService initialized with retry and circuit breaker");
    }
    
    /**
     * Search for issues in a project with resilience patterns applied
     * 
     * @param projectKey The project key
     * @param startAt Starting index for pagination
     * @param maxResults Maximum results per page
     * @return JiraSearchResult with resilience handling
     * @throws JiraServiceException if all retry attempts fail
     */
    public JiraSearchResult searchIssues(String projectKey, int startAt, int maxResults) 
            throws JiraServiceException {
        
        logger.debug("Searching issues for project {} with resilience patterns", projectKey);
        
        Supplier<JiraSearchResult> searchSupplier = () -> {
            try {
                return jiraApiClient.searchIssues(projectKey, startAt, maxResults);
            } catch (JiraApiClient.JiraApiException e) {
                throw new RuntimeException("API call failed", e);
            }
        };
        
        try {
            // Apply circuit breaker and retry patterns
            Supplier<JiraSearchResult> decoratedSupplier = Decorators.ofSupplier(searchSupplier)
                    .withRetry(retry)
                    .withCircuitBreaker(circuitBreaker)
                    .decorate();
            
            return decoratedSupplier.get();
            
        } catch (Exception e) {
            String message = String.format("Failed to search issues for project %s after all retry attempts", projectKey);
            logger.error(message, e);
            throw new JiraServiceException(message, e);
        }
    }
    
    /**
     * Get a specific issue with resilience patterns applied
     * 
     * @param issueKey The issue key
     * @return JiraIssue with resilience handling
     * @throws JiraServiceException if all retry attempts fail
     */
    public JiraIssue getIssue(String issueKey) throws JiraServiceException {
        logger.debug("Fetching issue {} with resilience patterns", issueKey);
        
        Supplier<JiraIssue> issueSupplier = () -> {
            try {
                return jiraApiClient.getIssue(issueKey);
            } catch (JiraApiClient.JiraApiException e) {
                throw new RuntimeException("API call failed", e);
            }
        };
        
        try {
            // Apply circuit breaker and retry patterns
            Supplier<JiraIssue> decoratedSupplier = Decorators.ofSupplier(issueSupplier)
                    .withRetry(retry)
                    .withCircuitBreaker(circuitBreaker)
                    .decorate();
            
            return decoratedSupplier.get();
            
        } catch (Exception e) {
            String message = String.format("Failed to fetch issue %s after all retry attempts", issueKey);
            logger.error(message, e);
            throw new JiraServiceException(message, e);
        }
    }
    
    /**
     * Get projects list with resilience patterns applied
     * 
     * @return Projects JSON string
     * @throws JiraServiceException if all retry attempts fail
     */
    public String getProjects() throws JiraServiceException {
        logger.debug("Fetching projects with resilience patterns");
        
        Supplier<String> projectsSupplier = () -> {
            try {
                return jiraApiClient.getProjects();
            } catch (JiraApiClient.JiraApiException e) {
                throw new RuntimeException("API call failed", e);
            }
        };
        
        try {
            // Apply circuit breaker and retry patterns
            Supplier<String> decoratedSupplier = Decorators.ofSupplier(projectsSupplier)
                    .withRetry(retry)
                    .withCircuitBreaker(circuitBreaker)
                    .decorate();
            
            return decoratedSupplier.get();
            
        } catch (Exception e) {
            String message = "Failed to fetch projects after all retry attempts";
            logger.error(message, e);
            throw new JiraServiceException(message, e);
        }
    }
    
    /**
     * Get circuit breaker metrics for monitoring
     * 
     * @return CircuitBreaker.Metrics
     */
    public CircuitBreaker.Metrics getCircuitBreakerMetrics() {
        return circuitBreaker.getMetrics();
    }
    
    /**
     * Get retry metrics for monitoring
     * 
     * @return Retry.Metrics
     */
    public Retry.Metrics getRetryMetrics() {
        return retry.getMetrics();
    }
    
    /**
     * Check if the circuit breaker is open
     * 
     * @return true if circuit breaker is open
     */
    public boolean isCircuitBreakerOpen() {
        return circuitBreaker.getState() == CircuitBreaker.State.OPEN;
    }
    
    /**
     * Close the underlying resources
     */
    public void close() {
        if (jiraApiClient != null) {
            jiraApiClient.close();
        }
        logger.info("ResilientJiraService closed");
    }
    
    /**
     * Create retry configuration
     */
    private Retry createRetry(JiraScraperConfig.RetryConfig retryConfig) {
        RetryConfig config = RetryConfig.custom()
                .maxAttempts(retryConfig.getMaxAttempts())
                .waitDuration(Duration.ofMillis(retryConfig.getWaitDuration()))
                .retryOnException(this::shouldRetry)
                .build();
        
        RetryRegistry retryRegistry = RetryRegistry.of(config);
        return retryRegistry.retry("jiraApiRetry");
    }
    
    /**
     * Create circuit breaker configuration
     */
    private CircuitBreaker createCircuitBreaker(JiraScraperConfig.CircuitBreakerConfig cbConfig) {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .failureRateThreshold(cbConfig.getFailureRateThreshold())
                .waitDurationInOpenState(Duration.ofMillis(cbConfig.getWaitDurationInOpenState()))
                .slidingWindowSize(cbConfig.getSlidingWindowSize())
                .minimumNumberOfCalls(cbConfig.getMinimumNumberOfCalls())
                .recordException(this::shouldRecordAsFailure)
                .build();
        
        CircuitBreakerRegistry circuitBreakerRegistry = CircuitBreakerRegistry.of(config);
        return circuitBreakerRegistry.circuitBreaker("jiraApiCircuitBreaker");
    }
    
    /**
     * Determine if an exception should trigger a retry
     */
    private boolean shouldRetry(Throwable throwable) {
        // Retry on network errors, timeouts, and server errors (5xx)
        if (throwable instanceof RuntimeException) {
            Throwable cause = throwable.getCause();
            if (cause instanceof JiraApiClient.JiraApiException) {
                String message = cause.getMessage();
                // Retry on rate limits, server errors, and network issues
                return message.contains("Rate limited") || 
                       message.contains("Server error") ||
                       message.contains("timeout") ||
                       message.contains("Failed to execute");
            }
        }
        
        // Don't retry on client errors (4xx except 429)
        return false;
    }
    
    /**
     * Determine if an exception should be recorded as a circuit breaker failure
     */
    private boolean shouldRecordAsFailure(Throwable throwable) {
        // Record server errors and network issues as failures
        // Don't record client errors (like 404) as failures
        if (throwable instanceof RuntimeException) {
            Throwable cause = throwable.getCause();
            if (cause instanceof JiraApiClient.JiraApiException) {
                String message = cause.getMessage();
                // Record server errors and network issues as failures
                return message.contains("Server error") ||
                       message.contains("timeout") ||
                       message.contains("Failed to execute");
            }
        }
        
        return true; // Default to recording as failure
    }
    
    /**
     * Add event listeners for monitoring and logging
     */
    private void addEventListeners() {
        // Retry event listeners
        retry.getEventPublisher()
                .onRetry(event -> logger.warn("Retry attempt {} for operation: {}", 
                                             event.getNumberOfRetryAttempts(),
                                             event.getName()))
                .onSuccess(event -> logger.debug("Operation succeeded after {} attempts: {}", 
                                                event.getNumberOfRetryAttempts(),
                                                event.getName()))
                .onError(event -> logger.error("Operation failed after {} attempts: {}", 
                                              event.getNumberOfRetryAttempts(),
                                              event.getName()));
        
        // Circuit breaker event listeners
        circuitBreaker.getEventPublisher()
                .onStateTransition(event -> logger.warn("Circuit breaker state transition: {} -> {}", 
                                                       event.getStateTransition().getFromState(),
                                                       event.getStateTransition().getToState()))
                .onFailureRateExceeded(event -> logger.error("Circuit breaker failure rate exceeded: {}%", 
                                                            event.getFailureRate()))
                .onCallNotPermitted(event -> logger.warn("Circuit breaker call not permitted: {}", 
                                                        event.getCircuitBreakerName()));
    }
    
    /**
     * Custom exception for service-level errors
     */
    public static class JiraServiceException extends Exception {
        public JiraServiceException(String message) {
            super(message);
        }
        
        public JiraServiceException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
