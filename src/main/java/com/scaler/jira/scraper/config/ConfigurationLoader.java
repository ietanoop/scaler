package com.scaler.jira.scraper.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * Configuration loader that reads YAML configuration files and creates
 * strongly-typed configuration objects.
 */
public class ConfigurationLoader {
    
    private static final Logger logger = LoggerFactory.getLogger(ConfigurationLoader.class);
    private static final String DEFAULT_CONFIG_FILE = "application.yml";
    
    private final ObjectMapper yamlMapper;
    
    public ConfigurationLoader() {
        this.yamlMapper = new ObjectMapper(new YAMLFactory());
    }
    
    /**
     * Load configuration from the default application.yml file in resources
     * 
     * @return JiraScraperConfig loaded from YAML
     * @throws ConfigurationException if configuration cannot be loaded or parsed
     */
    public JiraScraperConfig loadConfiguration() throws ConfigurationException {
        return loadConfiguration(DEFAULT_CONFIG_FILE);
    }
    
    /**
     * Load configuration from a specific file in the classpath
     * 
     * @param configFileName Name of the configuration file in resources
     * @return JiraScraperConfig loaded from YAML
     * @throws ConfigurationException if configuration cannot be loaded or parsed
     */
    public JiraScraperConfig loadConfiguration(String configFileName) throws ConfigurationException {
        logger.info("Loading configuration from classpath: {}", configFileName);
        
        try (InputStream inputStream = getClass().getClassLoader().getResourceAsStream(configFileName)) {
            if (inputStream == null) {
                throw new ConfigurationException("Configuration file not found in classpath: " + configFileName);
            }
            
            JiraScraperConfig config = yamlMapper.readValue(inputStream, JiraScraperConfig.class);
            validateConfiguration(config);
            
            logger.info("Configuration loaded successfully from: {}", configFileName);
            return config;
            
        } catch (IOException e) {
            throw new ConfigurationException("Failed to load configuration from: " + configFileName, e);
        }
    }
    
    /**
     * Load configuration from an external file path
     * 
     * @param configFilePath Path to the configuration file
     * @return JiraScraperConfig loaded from YAML
     * @throws ConfigurationException if configuration cannot be loaded or parsed
     */
    public JiraScraperConfig loadConfigurationFromPath(String configFilePath) throws ConfigurationException {
        logger.info("Loading configuration from file: {}", configFilePath);
        
        Path path = Paths.get(configFilePath);
        if (!Files.exists(path)) {
            throw new ConfigurationException("Configuration file not found: " + configFilePath);
        }
        
        try {
            JiraScraperConfig config = yamlMapper.readValue(path.toFile(), JiraScraperConfig.class);
            validateConfiguration(config);
            
            logger.info("Configuration loaded successfully from: {}", configFilePath);
            return config;
            
        } catch (IOException e) {
            throw new ConfigurationException("Failed to load configuration from: " + configFilePath, e);
        }
    }
    
    /**
     * Validate the loaded configuration to ensure all required fields are present
     * 
     * @param config Configuration to validate
     * @throws ConfigurationException if configuration is invalid
     */
    private void validateConfiguration(JiraScraperConfig config) throws ConfigurationException {
        if (config == null) {
            throw new ConfigurationException("Configuration is null");
        }
        
        // Validate Jira configuration
        if (config.getJira() == null) {
            throw new ConfigurationException("Jira configuration is missing");
        }
        
        if (config.getJira().getBaseUrl() == null || config.getJira().getBaseUrl().trim().isEmpty()) {
            throw new ConfigurationException("Jira base URL is required");
        }
        
        if (config.getJira().getProjects() == null || config.getJira().getProjects().isEmpty()) {
            throw new ConfigurationException("At least one Jira project must be specified");
        }
        
        // Validate API configuration
        if (config.getJira().getApi() == null) {
            throw new ConfigurationException("Jira API configuration is missing");
        }
        
        if (config.getJira().getApi().getMaxResults() <= 0) {
            throw new ConfigurationException("API maxResults must be greater than 0");
        }
        
        // Validate rate limiting
        if (config.getJira().getRateLimit() == null) {
            throw new ConfigurationException("Rate limit configuration is missing");
        }
        
        if (config.getJira().getRateLimit().getRequestsPerSecond() <= 0) {
            throw new ConfigurationException("Rate limit requestsPerSecond must be greater than 0");
        }
        
        // Validate scraping configuration
        if (config.getScraping() == null) {
            throw new ConfigurationException("Scraping configuration is missing");
        }
        
        if (config.getScraping().getOutput() == null) {
            throw new ConfigurationException("Output configuration is missing");
        }
        
        // Validate resilience configuration
        if (config.getResilience() == null) {
            throw new ConfigurationException("Resilience configuration is missing");
        }
        
        if (config.getResilience().getRetry() == null) {
            throw new ConfigurationException("Retry configuration is missing");
        }
        
        if (config.getResilience().getRetry().getMaxAttempts() <= 0) {
            throw new ConfigurationException("Retry maxAttempts must be greater than 0");
        }
        
        logger.debug("Configuration validation completed successfully");
    }
    
    /**
     * Save configuration to a YAML file
     * 
     * @param config Configuration to save
     * @param filePath Path where to save the configuration
     * @throws ConfigurationException if configuration cannot be saved
     */
    public void saveConfiguration(JiraScraperConfig config, String filePath) throws ConfigurationException {
        logger.info("Saving configuration to: {}", filePath);
        
        try {
            Path path = Paths.get(filePath);
            // Create parent directories if they don't exist
            if (path.getParent() != null) {
                Files.createDirectories(path.getParent());
            }
            
            yamlMapper.writeValue(path.toFile(), config);
            logger.info("Configuration saved successfully to: {}", filePath);
            
        } catch (IOException e) {
            throw new ConfigurationException("Failed to save configuration to: " + filePath, e);
        }
    }
    
    /**
     * Custom exception for configuration-related errors
     */
    public static class ConfigurationException extends Exception {
        public ConfigurationException(String message) {
            super(message);
        }
        
        public ConfigurationException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
