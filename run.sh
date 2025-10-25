#!/bin/bash

# Jira Scraper Runner Script
# This script provides convenient ways to build and run the Jira scraper

set -e  # Exit on any error

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Configuration
JAR_NAME="jira-scraper-1.0.0.jar"
TARGET_JAR="target/${JAR_NAME}"

print_header() {
    echo -e "${BLUE}"
    echo "╔════════════════════════════════════════╗"
    echo "║          Jira Scraper v1.0.0           ║"
    echo "║     Apache Jira to LLM Training Data   ║"
    echo "╚════════════════════════════════════════╝"
    echo -e "${NC}"
}

print_usage() {
    echo -e "${YELLOW}Usage: $0 [command] [options]${NC}"
    echo ""
    echo "Commands:"
    echo "  build         - Build the application"
    echo "  run           - Build and run with default configuration"
    echo "  scrape        - Run scraping with options"
    echo "  validate      - Validate configuration file"
    echo "  status        - Check scraping status"
    echo "  clean         - Clean build artifacts"
    echo "  test          - Run unit tests"
    echo ""
    echo "Examples:"
    echo "  $0 run                                    # Quick start with defaults"
    echo "  $0 scrape --projects KAFKA,SPARK         # Scrape specific projects"
    echo "  $0 scrape --config my-config.yml         # Use custom config"
    echo "  $0 scrape --dry-run                      # Validate without scraping"
    echo "  $0 validate src/main/resources/application.yml"
    echo ""
}

check_java() {
    if ! command -v java &> /dev/null; then
        echo -e "${RED}Error: Java is not installed or not in PATH${NC}"
        echo "Please install Java 21 and try again"
        exit 1
    fi
    
    JAVA_VERSION=$(java -version 2>&1 | awk -F '"' '/version/ {print $2}')
    JAVA_MAJOR=$(echo $JAVA_VERSION | cut -d'.' -f1)
    
    if [ "$JAVA_MAJOR" -lt "21" ]; then
        echo -e "${RED}Error: Java 21 or higher is required (found: $JAVA_VERSION)${NC}"
        exit 1
    fi
    
    echo -e "${GREEN}✓ Java $JAVA_VERSION detected${NC}"
}

check_maven() {
    if ! command -v mvn &> /dev/null; then
        echo -e "${RED}Error: Maven is not installed or not in PATH${NC}"
        echo "Please install Maven 3.6+ and try again"
        exit 1
    fi
    
    MVN_VERSION=$(mvn -version | head -n1 | awk '{print $3}')
    echo -e "${GREEN}✓ Maven $MVN_VERSION detected${NC}"
}

build_application() {
    echo -e "${BLUE}Building application...${NC}"
    
    if [ ! -f "pom.xml" ]; then
        echo -e "${RED}Error: pom.xml not found. Make sure you're in the project directory.${NC}"
        exit 1
    fi
    
    mvn clean package -q
    
    if [ $? -eq 0 ]; then
        echo -e "${GREEN}✓ Build successful${NC}"
        echo -e "  JAR location: ${TARGET_JAR}"
    else
        echo -e "${RED}✗ Build failed${NC}"
        exit 1
    fi
}

ensure_built() {
    if [ ! -f "$TARGET_JAR" ]; then
        echo -e "${YELLOW}JAR not found, building first...${NC}"
        build_application
    fi
}

run_scraper() {
    ensure_built
    
    echo -e "${BLUE}Starting Jira scraper...${NC}"
    echo -e "${YELLOW}Press Ctrl+C to stop gracefully${NC}"
    echo ""
    
    # Create logs directory
    mkdir -p logs
    
    java -jar "$TARGET_JAR" "$@"
}

clean_build() {
    echo -e "${BLUE}Cleaning build artifacts...${NC}"
    mvn clean -q
    
    # Also clean output directory if it exists
    if [ -d "output" ]; then
        echo -e "${YELLOW}Do you want to clean the output directory as well? (y/N)${NC}"
        read -r response
        if [[ "$response" =~ ^[Yy]$ ]]; then
            rm -rf output/
            echo -e "${GREEN}✓ Output directory cleaned${NC}"
        fi
    fi
    
    echo -e "${GREEN}✓ Build artifacts cleaned${NC}"
}

run_tests() {
    echo -e "${BLUE}Running unit tests...${NC}"
    mvn test
    
    if [ $? -eq 0 ]; then
        echo -e "${GREEN}✓ All tests passed${NC}"
    else
        echo -e "${RED}✗ Some tests failed${NC}"
        exit 1
    fi
}

validate_config() {
    ensure_built
    
    CONFIG_FILE="$1"
    if [ -z "$CONFIG_FILE" ]; then
        CONFIG_FILE="src/main/resources/application.yml"
    fi
    
    echo -e "${BLUE}Validating configuration: $CONFIG_FILE${NC}"
    java -jar "$TARGET_JAR" validate "$CONFIG_FILE"
}

show_status() {
    ensure_built
    
    echo -e "${BLUE}Checking scraper status...${NC}"
    java -jar "$TARGET_JAR" status "$@"
}

create_sample_config() {
    SAMPLE_CONFIG="sample-config.yml"
    
    if [ -f "$SAMPLE_CONFIG" ]; then
        echo -e "${YELLOW}Sample configuration already exists: $SAMPLE_CONFIG${NC}"
        return
    fi
    
    cat > "$SAMPLE_CONFIG" << 'EOF'
# Sample Jira Scraper Configuration
# Copy this file and modify as needed

jira:
  baseUrl: "https://issues.apache.org/jira"
  projects:
    - "KAFKA"     # Apache Kafka
    - "SPARK"     # Apache Spark  
    - "HADOOP"    # Apache Hadoop
  api:
    maxResults: 50
    fields: "summary,description,status,priority,assignee,reporter,created,updated,labels,components,comments,issuetype,project"
  rateLimit:
    requestsPerSecond: 2      # Conservative rate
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
EOF

    echo -e "${GREEN}✓ Sample configuration created: $SAMPLE_CONFIG${NC}"
    echo -e "  Edit this file and use it with: $0 scrape --config $SAMPLE_CONFIG"
}

# Main script logic
case "$1" in
    "build")
        print_header
        check_java
        check_maven
        build_application
        ;;
    "run")
        print_header
        check_java
        check_maven
        shift
        run_scraper scrape "$@"
        ;;
    "scrape")
        print_header
        check_java
        shift
        run_scraper scrape "$@"
        ;;
    "validate")
        print_header
        check_java
        shift
        validate_config "$@"
        ;;
    "status")
        print_header
        check_java
        shift
        show_status "$@"
        ;;
    "clean")
        print_header
        check_maven
        clean_build
        ;;
    "test")
        print_header
        check_java
        check_maven
        run_tests
        ;;
    "sample-config")
        create_sample_config
        ;;
    "help"|"--help"|"-h")
        print_header
        print_usage
        ;;
    "")
        print_header
        print_usage
        ;;
    *)
        echo -e "${RED}Error: Unknown command '$1'${NC}"
        print_usage
        exit 1
        ;;
esac
