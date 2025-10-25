package com.scaler.jira.scraper.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.scaler.jira.scraper.config.JiraScraperConfig;
import com.scaler.jira.scraper.model.JiraIssue;
import com.scaler.jira.scraper.model.JiraSearchResult;
import okhttp3.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * HTTP client for interacting with Jira REST API.
 * Handles authentication, rate limiting, pagination, and error responses.
 */
public class JiraApiClient {
    
    private static final Logger logger = LoggerFactory.getLogger(JiraApiClient.class);
    
    private final OkHttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String baseUrl;
    private final JiraScraperConfig.JiraConfig config;
    private final RateLimiter rateLimiter;
    
    // HTTP status codes
    private static final int HTTP_OK = 200;
    private static final int HTTP_TOO_MANY_REQUESTS = 429;
    private static final int HTTP_INTERNAL_SERVER_ERROR = 500;
    
    public JiraApiClient(JiraScraperConfig.JiraConfig config) {
        this.config = config;
        this.baseUrl = config.getBaseUrl();
        
        // Initialize HTTP client with timeouts and connection pooling
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .connectionPool(new ConnectionPool(5, 5, TimeUnit.MINUTES))
                .addInterceptor(new UserAgentInterceptor())
                .addInterceptor(new LoggingInterceptor())
                .build();
        
        // Initialize JSON mapper with JSR310 support for LocalDateTime
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        
        // Initialize rate limiter
        this.rateLimiter = new RateLimiter(
                config.getRateLimit().getRequestsPerSecond(),
                config.getRateLimit().getBurstCapacity()
        );
        
        logger.info("JiraApiClient initialized for base URL: {}", baseUrl);
    }
    
    /**
     * Search for issues in a specific project
     * 
     * @param projectKey The project key (e.g., "KAFKA", "SPARK")
     * @param startAt Starting index for pagination
     * @param maxResults Maximum results per page
     * @return JiraSearchResult containing issues and pagination info
     * @throws JiraApiException if the API call fails
     */
    public JiraSearchResult searchIssues(String projectKey, int startAt, int maxResults) 
            throws JiraApiException {
        
        // Apply rate limiting
        rateLimiter.acquire();
        
        // Build JQL query
        String jql = String.format("project = %s ORDER BY created DESC", projectKey);
        
        // Build URL with parameters
        HttpUrl.Builder urlBuilder = HttpUrl.parse(baseUrl + config.getApi().getSearchEndpoint())
                .newBuilder()
                .addQueryParameter("jql", jql)
                .addQueryParameter("startAt", String.valueOf(startAt))
                .addQueryParameter("maxResults", String.valueOf(maxResults))
                .addQueryParameter("fields", config.getApi().getFields())
                .addQueryParameter("expand", "changelog");
        
        String url = urlBuilder.build().toString();
        
        logger.debug("Searching issues for project {} - startAt: {}, maxResults: {}", 
                     projectKey, startAt, maxResults);
        
        Request request = new Request.Builder()
                .url(url)
                .get()
                .build();
        
        try (Response response = httpClient.newCall(request).execute()) {
            return handleSearchResponse(response, projectKey, startAt);
        } catch (IOException e) {
            throw new JiraApiException("Failed to execute search request for project: " + projectKey, e);
        }
    }
    
    /**
     * Get a specific issue by key with full details
     * 
     * @param issueKey The issue key (e.g., "KAFKA-12345")
     * @return JiraIssue with full details
     * @throws JiraApiException if the API call fails
     */
    public JiraIssue getIssue(String issueKey) throws JiraApiException {
        // Apply rate limiting
        rateLimiter.acquire();
        
        String url = baseUrl + config.getApi().getIssueEndpoint() + "/" + 
                     URLEncoder.encode(issueKey, StandardCharsets.UTF_8) + 
                     "?fields=" + URLEncoder.encode(config.getApi().getFields(), StandardCharsets.UTF_8) +
                     "&expand=changelog,comments";
        
        logger.debug("Fetching issue details for: {}", issueKey);
        
        Request request = new Request.Builder()
                .url(url)
                .get()
                .build();
        
        try (Response response = httpClient.newCall(request).execute()) {
            return handleIssueResponse(response, issueKey);
        } catch (IOException e) {
            throw new JiraApiException("Failed to fetch issue: " + issueKey, e);
        }
    }
    
    /**
     * Get all projects accessible through the API
     * 
     * @return Array of project information
     * @throws JiraApiException if the API call fails
     */
    public String getProjects() throws JiraApiException {
        // Apply rate limiting
        rateLimiter.acquire();
        
        String url = baseUrl + "/rest/api/2/project";
        
        Request request = new Request.Builder()
                .url(url)
                .get()
                .build();
        
        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new JiraApiException("Failed to fetch projects: " + response.code() + " " + response.message());
            }
            
            ResponseBody body = response.body();
            if (body == null) {
                throw new JiraApiException("Empty response body when fetching projects");
            }
            
            return body.string();
        } catch (IOException e) {
            throw new JiraApiException("Failed to fetch projects", e);
        }
    }
    
    /**
     * Handle search API response
     */
    private JiraSearchResult handleSearchResponse(Response response, String projectKey, int startAt) 
            throws JiraApiException, IOException {
        
        if (response.code() == HTTP_TOO_MANY_REQUESTS) {
            // Handle rate limiting
            String retryAfter = response.header("Retry-After");
            long waitTime = retryAfter != null ? Long.parseLong(retryAfter) * 1000 : 5000;
            logger.warn("Rate limited for project {}. Waiting {} ms", projectKey, waitTime);
            
            try {
                Thread.sleep(waitTime);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new JiraApiException("Interrupted while waiting for rate limit", e);
            }
            
            throw new JiraApiException("Rate limited. Retry after " + waitTime + " ms");
        }
        
        if (response.code() >= HTTP_INTERNAL_SERVER_ERROR) {
            throw new JiraApiException("Server error: " + response.code() + " " + response.message());
        }
        
        if (!response.isSuccessful()) {
            throw new JiraApiException("API error: " + response.code() + " " + response.message());
        }
        
        ResponseBody body = response.body();
        if (body == null) {
            throw new JiraApiException("Empty response body for search in project: " + projectKey);
        }
        
        try {
            String responseBody = body.string();
            JiraSearchResult result = objectMapper.readValue(responseBody, JiraSearchResult.class);
            
            logger.debug("Search successful for project {}: found {} issues (total: {})", 
                        projectKey, result.getIssuesCount(), result.getTotal());
            
            return result;
        } catch (Exception e) {
            throw new JiraApiException("Failed to parse search response for project: " + projectKey, e);
        }
    }
    
    /**
     * Handle individual issue API response
     */
    private JiraIssue handleIssueResponse(Response response, String issueKey) 
            throws JiraApiException, IOException {
        
        if (response.code() == HTTP_TOO_MANY_REQUESTS) {
            String retryAfter = response.header("Retry-After");
            long waitTime = retryAfter != null ? Long.parseLong(retryAfter) * 1000 : 5000;
            logger.warn("Rate limited for issue {}. Waiting {} ms", issueKey, waitTime);
            
            try {
                Thread.sleep(waitTime);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new JiraApiException("Interrupted while waiting for rate limit", e);
            }
            
            throw new JiraApiException("Rate limited. Retry after " + waitTime + " ms");
        }
        
        if (!response.isSuccessful()) {
            throw new JiraApiException("Failed to fetch issue " + issueKey + ": " + 
                                     response.code() + " " + response.message());
        }
        
        ResponseBody body = response.body();
        if (body == null) {
            throw new JiraApiException("Empty response body for issue: " + issueKey);
        }
        
        try {
            String responseBody = body.string();
            JiraIssue issue = objectMapper.readValue(responseBody, JiraIssue.class);
            
            logger.debug("Issue {} fetched successfully", issueKey);
            return issue;
        } catch (Exception e) {
            throw new JiraApiException("Failed to parse issue response for: " + issueKey, e);
        }
    }
    
    /**
     * Close the HTTP client and release resources
     */
    public void close() {
        if (httpClient != null) {
            httpClient.dispatcher().executorService().shutdown();
            httpClient.connectionPool().evictAll();
        }
        logger.info("JiraApiClient closed");
    }
    
    /**
     * Simple rate limiter implementation
     */
    private static class RateLimiter {
        private final double requestsPerSecond;
        private final int burstCapacity;
        private long lastRefillTime;
        private int tokens;
        
        public RateLimiter(double requestsPerSecond, int burstCapacity) {
            this.requestsPerSecond = requestsPerSecond;
            this.burstCapacity = burstCapacity;
            this.tokens = burstCapacity;
            this.lastRefillTime = System.currentTimeMillis();
        }
        
        public synchronized void acquire() {
            refillTokens();
            
            while (tokens <= 0) {
                try {
                    long waitTime = (long) (1000.0 / requestsPerSecond);
                    Thread.sleep(waitTime);
                    refillTokens();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("Interrupted while rate limiting", e);
                }
            }
            
            tokens--;
        }
        
        private void refillTokens() {
            long now = System.currentTimeMillis();
            long timePassed = now - lastRefillTime;
            
            if (timePassed > 0) {
                int tokensToAdd = (int) (timePassed * requestsPerSecond / 1000.0);
                tokens = Math.min(burstCapacity, tokens + tokensToAdd);
                lastRefillTime = now;
            }
        }
    }
    
    /**
     * Interceptor to add User-Agent header
     */
    private static class UserAgentInterceptor implements Interceptor {
        @Override
        public Response intercept(Chain chain) throws IOException {
            Request originalRequest = chain.request();
            Request requestWithUserAgent = originalRequest.newBuilder()
                    .header("User-Agent", "Jira-Scraper/1.0.0 (Educational Purpose)")
                    .build();
            return chain.proceed(requestWithUserAgent);
        }
    }
    
    /**
     * Interceptor for request/response logging
     */
    private static class LoggingInterceptor implements Interceptor {
        private static final Logger logger = LoggerFactory.getLogger(LoggingInterceptor.class);
        
        @Override
        public Response intercept(Chain chain) throws IOException {
            Request request = chain.request();
            
            long startTime = System.nanoTime();
            logger.debug("Sending request to {}", request.url());
            
            Response response = chain.proceed(request);
            
            long duration = Duration.ofNanos(System.nanoTime() - startTime).toMillis();
            logger.debug("Received response {} in {} ms", response.code(), duration);
            
            return response;
        }
    }
    
    /**
     * Custom exception for Jira API errors
     */
    public static class JiraApiException extends Exception {
        public JiraApiException(String message) {
            super(message);
        }
        
        public JiraApiException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
