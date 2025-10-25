# Jira Scraper for LLM Training Data

A robust, fault-tolerant web scraping system that extracts public issue data from Apache's Jira instance and transforms it into structured JSONL format suitable for Large Language Model (LLM) training.

## 🎯 Overview

This system is designed to:
- **Scrape** issue data from Apache's public Jira projects
- **Handle** network failures, rate limits, and data inconsistencies gracefully
- **Transform** raw Jira data into clean, structured format for ML training
- **Resume** from interruptions using checkpoint-based recovery
- **Scale** efficiently with configurable batching and rate limiting

## 🏗️ Architecture

### Core Components

```
┌─────────────────┐    ┌─────────────────┐    ┌─────────────────┐
│  CLI Interface  │    │  Configuration  │    │  Checkpoint     │
│  (PicoCLI)     │    │  Management     │    │  Service        │
└─────────────────┘    └─────────────────┘    └─────────────────┘
         │                       │                       │
         └───────────────────────┼───────────────────────┘
                                 │
                    ┌─────────────────┐
                    │  Scraping       │
                    │  Service        │
                    │  (Orchestrator) │
                    └─────────────────┘
                             │
            ┌────────────────┼────────────────┐
            │                │                │
   ┌─────────────────┐ ┌─────────────────┐ ┌─────────────────┐
   │  Resilient      │ │  Data           │ │  Output         │
   │  Jira Service   │ │  Transformation │ │  Management     │
   │  (Retry/CB)     │ │  Service        │ │  (JSONL)        │
   └─────────────────┘ └─────────────────┘ └─────────────────┘
            │
   ┌─────────────────┐
   │  Jira API       │
   │  Client         │
   │  (HTTP/Rate)    │
   └─────────────────┘
```

### Key Features

- **🔄 Fault Tolerance**: Circuit breaker and retry patterns with exponential backoff
- **⚡ Rate Limiting**: Configurable rate limiting to respect Jira's API limits
- **📊 Resumable**: Checkpoint-based recovery allows resuming from interruptions
- **🔧 Configurable**: YAML-based configuration for all aspects of scraping
- **📈 Monitoring**: Real-time progress tracking and detailed logging
- **🎯 LLM-Ready**: Generates multiple training tasks (summarization, QnA, classification)

## 🚀 Quick Start

### Prerequisites

- **Java 21** (required)
- **Maven 3.6+** (for building)
- **Internet access** to Apache Jira (issues.apache.org)

### Installation

1. **Clone the repository**:
   ```bash
   git clone <repository-url>
   cd Scaler
   ```

2. **Build the application**:
   ```bash
   mvn clean package
   ```

3. **Run with default configuration**:
   ```bash
   java -jar target/jira-scraper-1.0.0.jar scrape
   ```

### Basic Usage

```bash
# Start scraping with default settings
java -jar target/jira-scraper-1.0.0.jar scrape

# Scrape specific projects
java -jar target/jira-scraper-1.0.0.jar scrape --projects KAFKA,SPARK,HADOOP

# Use custom configuration
java -jar target/jira-scraper-1.0.0.jar scrape --config my-config.yml

# Dry run to validate configuration
java -jar target/jira-scraper-1.0.0.jar scrape --dry-run

# Custom output directory
java -jar target/jira-scraper-1.0.0.jar scrape --output /path/to/output
```

## ⚙️ Configuration

The system uses YAML configuration files. Default configuration is in `src/main/resources/application.yml`.

### Sample Configuration

```yaml
jira:
  baseUrl: "https://issues.apache.org/jira"
  projects:
    - "KAFKA"
    - "SPARK" 
    - "HADOOP"
  api:
    maxResults: 50
    fields: "summary,description,status,priority,assignee,reporter,created,updated,labels,components,comments,issuetype,project"
  rateLimit:
    requestsPerSecond: 2
    burstCapacity: 5

scraping:
  output:
    directory: "./output"
    rawDataFile: "raw_jira_data.json"
    transformedDataFile: "llm_training_data.jsonl"
    checkpointFile: "scraping_checkpoint.json"
  batch:
    size: 100
    flushInterval: 1000
  resume:
    enabled: true
    saveInterval: 50

resilience:
  retry:
    maxAttempts: 3
    waitDuration: 2000
    exponentialBackoffMultiplier: 2.0
  circuitBreaker:
    failureRateThreshold: 50
    waitDurationInOpenState: 30000
    slidingWindowSize: 100
```

### Configuration Options

| Section | Parameter | Description | Default |
|---------|-----------|-------------|---------|
| `jira.rateLimit` | `requestsPerSecond` | API calls per second | 2 |
| `jira.api` | `maxResults` | Results per API call | 50 |
| `scraping.batch` | `size` | Issues per batch | 100 |
| `scraping.resume` | `enabled` | Enable checkpoint recovery | true |
| `resilience.retry` | `maxAttempts` | Max retry attempts | 3 |
| `resilience.circuitBreaker` | `failureRateThreshold` | Failure rate % to open circuit | 50 |

## 📊 Output Format

### Raw Data Output

Raw Jira issues are saved as JSON objects (one per line) containing complete issue data:

```json
{
  "id": "12345",
  "key": "KAFKA-10001",
  "fields": {
    "summary": "Issue title",
    "description": "Detailed description...",
    "status": {"name": "Open"},
    "priority": {"name": "Major"},
    "comments": {"comments": [...]}
  }
}
```

### LLM Training Data Output

Transformed data suitable for ML training (JSONL format):

```json
{
  "issue_id": "12345",
  "issue_key": "KAFKA-10001",
  "project_key": "KAFKA",
  "title": "Issue title",
  "description": "Cleaned description...",
  "full_text": "Combined title, description, and comments...",
  "metadata": {
    "status": "Open",
    "priority": "Major",
    "issue_type": "Bug",
    "comment_count": 5
  },
  "training_tasks": [
    {
      "task_type": "summarization",
      "input": "Full issue text...",
      "target": "Generated summary..."
    },
    {
      "task_type": "classification",
      "input": "Issue description",
      "target": "{\"type\":\"Bug\",\"priority\":\"Major\"}"
    }
  ]
}
```

### Generated Training Tasks

The system automatically generates multiple training tasks:

- **📝 Summarization**: Generate concise summaries
- **🏷️ Classification**: Classify issue type, priority, status
- **❓ QnA**: Question-answer pairs about issue content
- **🔍 Entity Extraction**: Extract project, component, label entities
- **📊 Sentiment Analysis**: Analyze comment sentiment

## 🛡️ Error Handling & Resilience

### Network Resilience

- **Retry Logic**: Exponential backoff with configurable attempts
- **Circuit Breaker**: Automatic failover when error rate exceeds threshold
- **Rate Limiting**: Built-in rate limiting to avoid 429 errors
- **Timeout Handling**: Configurable connection and read timeouts

### Data Quality

- **Validation**: Input validation and data quality checks
- **Sanitization**: Text cleaning and normalization
- **Error Recovery**: Graceful handling of malformed data
- **Logging**: Comprehensive error logging and monitoring

### Edge Cases Handled

1. **Empty/Null Fields**: Graceful handling of missing data
2. **Large Issues**: Text truncation for very long descriptions
3. **Rate Limits**: Automatic backoff on 429 responses
4. **Network Failures**: Retry with exponential backoff
5. **Date Format Variations**: Handles timezone-aware timestamps from Jira API
6. **Malformed JSON**: Error logging and skipping bad records
7. **Disk Space**: Batch processing to manage memory usage
8. **Interruptions**: Checkpoint-based recovery

## 📈 Monitoring & Progress

### Real-time Progress

```bash
# Show progress every 30 seconds (default)
java -jar target/jira-scraper-1.0.0.jar scrape --progress 30

# Output example:
[14:32:15] Progress: 45.2% | Processed: 1,205 | Transformed: 1,180 | Status: IN_PROGRESS
```

### Log Files

- **Application Logs**: `./logs/jira-scraper.log`
- **Error Logs**: `./logs/jira-scraper-errors.log`
- **Checkpoint**: `./output/scraping_checkpoint.json`

### Checkpoint Recovery

The system automatically saves progress and can resume from interruptions:

```json
{
  "session_id": "scraping_1698765432_a1b2",
  "status": "IN_PROGRESS",
  "total_projects": 3,
  "completed_projects": 1,
  "current_project": "KAFKA",
  "total_issues_processed": 1205,
  "project_progress": {
    "KAFKA": {
      "total_issues": 2500,
      "processed_issues": 1205,
      "last_start_at": 1200
    }
  }
}
```

## 🔧 Advanced Usage

### Custom Configuration

Create a custom configuration file:

```yaml
# my-config.yml
jira:
  baseUrl: "https://issues.apache.org/jira"
  projects: ["SPARK", "FLINK"]
  rateLimit:
    requestsPerSecond: 1  # More conservative
scraping:
  output:
    directory: "/data/jira-scrape"
  batch:
    size: 50  # Smaller batches
```

Run with custom config:
```bash
java -jar target/jira-scraper-1.0.0.jar scrape --config my-config.yml
```

### Development Mode

For development and testing:

```bash
# Validate configuration only
java -jar target/jira-scraper-1.0.0.jar validate my-config.yml

# Dry run (no actual scraping)
java -jar target/jira-scraper-1.0.0.jar scrape --dry-run

# Enable debug logging
java -Dlogging.level.com.scaler.jira.scraper=DEBUG -jar target/jira-scraper-1.0.0.jar scrape
```

### Performance Tuning

For large-scale scraping:

```yaml
# High-performance configuration
jira:
  rateLimit:
    requestsPerSecond: 5      # Increase if Jira allows
    burstCapacity: 10
  api:
    maxResults: 100           # Maximum allowed by Jira

scraping:
  batch:
    size: 500                 # Larger batches
    flushInterval: 2000       # Less frequent disk writes
  resume:
    saveInterval: 100         # Less frequent checkpoints

resilience:
  retry:
    maxAttempts: 5            # More aggressive retries
```

## 🧪 Testing

### Unit Tests

Run unit tests:
```bash
mvn test
```

### Integration Tests

Run integration tests (requires network access):
```bash
mvn verify -P integration-tests
```

### Manual Testing

Test individual components:

```bash
# Test configuration loading
java -cp target/classes com.scaler.jira.scraper.config.ConfigurationLoader

# Test API connectivity
java -cp target/classes com.scaler.jira.scraper.client.JiraApiClient
```

## 🚨 Troubleshooting

### Common Issues

**1. Rate Limiting (429 errors)**
```yaml
# Solution: Reduce rate limit
jira:
  rateLimit:
    requestsPerSecond: 1
```

**2. Out of Memory**
```bash
# Solution: Increase heap size
java -Xmx4g -jar target/jira-scraper-1.0.0.jar scrape
```

**3. Connection Timeouts**
```yaml
# Solution: Increase timeouts in code or use proxy
resilience:
  retry:
    maxAttempts: 5
    waitDuration: 5000
```

**4. Date Parsing Issues**
```
Error: Failed to deserialize java.time.LocalDateTime: Text '2025-10-25T16:30:53.000+0000' could not be parsed
```
```bash
# Solution: This is automatically handled in v1.0.0+
# The system now properly handles Jira's timezone-aware date formats
# If you encounter this in older versions, ensure you're using the latest build
mvn clean package
```

**5. Disk Space Issues**
```yaml
# Solution: Reduce batch sizes
scraping:
  batch:
    size: 50
    flushInterval: 500
```

### Debug Mode

Enable detailed logging:
```bash
java -Dlogging.level.root=DEBUG -jar target/jira-scraper-1.0.0.jar scrape
```

### Recovery from Failures

If scraping fails, you can:

1. **Resume from checkpoint** (automatic on restart)
2. **Skip problematic project**:
   ```yaml
   jira:
     projects: ["KAFKA", "HADOOP"]  # Remove SPARK if it's failing
   ```
3. **Reset and start fresh**:
   ```bash
   rm -rf output/  # Remove checkpoint and output files
   ```

## 📝 API Rate Limits & Ethics

### Respectful Scraping

This tool is designed to respect Apache Jira's infrastructure:

- **Conservative Rate Limits**: Default 2 requests/second
- **User-Agent**: Identifies itself as educational tool
- **Public Data Only**: Only accesses publicly available issues
- **No Authentication**: Uses public API endpoints only

### Apache Jira Guidelines

- ✅ Public issues are freely accessible
- ✅ No authentication required for public data
- ✅ Respectful rate limiting implemented
- ✅ Educational/research purpose
- ❌ Don't overwhelm the servers
- ❌ Don't scrape private/restricted data

## 🔄 Future Improvements

### Planned Features

- [ ] **Multi-threading**: Parallel processing of multiple projects
- [ ] **Data Validation**: More sophisticated data quality checks
- [ ] **Export Formats**: Support for CSV, Parquet output
- [ ] **Filtering**: Advanced filtering by date, status, etc.
- [ ] **Incremental Updates**: Only scrape new/updated issues
- [ ] **Metrics Dashboard**: Web-based monitoring interface
- [ ] **Plugin System**: Extensible transformation pipeline

### Optimization Ideas

- [ ] **Caching**: HTTP response caching
- [ ] **Compression**: Compress output files
- [ ] **Streaming**: Process data without loading everything in memory
- [ ] **Database Support**: Store data in PostgreSQL/MongoDB
- [ ] **Cloud Storage**: Direct upload to S3/GCS

## 🤝 Contributing

### Development Setup

1. **Prerequisites**: Java 21, Maven 3.6+
2. **Clone and build**:
   ```bash
   git clone <repo>
   cd Scaler
   mvn clean compile
   ```
3. **Run tests**: `mvn test`
4. **Code style**: Follow Google Java Style Guide

### Architecture Decisions

- **OkHttp**: Chosen for robust HTTP client with connection pooling
- **Jackson**: JSON processing with strong type safety
- **Resilience4j**: Industry-standard resilience patterns
- **PicoCLI**: Modern, annotation-based CLI framework
- **SLF4J + Logback**: Flexible, performant logging


## 📞 Support

For issues and questions:

1. **Check logs**: `./logs/jira-scraper.log`
2. **Review configuration**: Validate with `validate` command
3. **Check network**: Ensure connectivity to issues.apache.org
4. **GitHub Issues**: Report bugs and feature requests

---

**⚡ Built with Java 21, Maven, and lots of ☕**
