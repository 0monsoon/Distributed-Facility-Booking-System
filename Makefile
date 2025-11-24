# Makefile for Facility Booking System
# Java version

# Compiler and flags
JAVAC = javac
JAVA = java
JAVAC_FLAGS = -cp src -d bin -sourcepath src

# Directories
SRC_DIR = src
BIN_DIR = bin
COMMON_DIR = src/common

# Source files
JAVA_SOURCES = $(wildcard $(SRC_DIR)/*.java)
COMMON_SOURCES = $(wildcard $(COMMON_DIR)/*.c)

# Class files
JAVA_CLASSES = $(JAVA_SOURCES:$(SRC_DIR)/%.java=$(BIN_DIR)/%.class)

# Default target
all: compile

# Compile Java sources
compile: $(BIN_DIR) $(JAVA_CLASSES)

$(BIN_DIR):
	mkdir -p $(BIN_DIR)

$(BIN_DIR)/%.class: $(SRC_DIR)/%.java
	$(JAVAC) $(JAVAC_FLAGS) $<

# Run server
run-server: compile
	$(JAVA) -cp $(BIN_DIR) FacilityBookingServer

# Run server with custom parameters
run-server-custom: compile
	$(JAVA) -cp $(BIN_DIR) FacilityBookingServer -p 8888 -s at-most-once -t 30000 -d 0.0

# Run test client
run-client: compile
	$(JAVA) -cp $(BIN_DIR) TestClient localhost 8888

# Run server with at-least-once semantics
run-server-at-least-once: compile
	$(JAVA) -cp $(BIN_DIR) FacilityBookingServer -s at-least-once

# Run server with message dropping simulation
run-server-with-drops: compile
	$(JAVA) -cp $(BIN_DIR) FacilityBookingServer -d 0.1

# Test call semantics
test-semantics: compile
	$(JAVA) -cp $(BIN_DIR) CallSemantics

# Clean compiled files
clean:
	rm -rf $(BIN_DIR)

# Clean all generated files
distclean: clean
	rm -f *.log

# Help
help:
	@echo "Available targets:"
	@echo "  all                    - Compile all Java sources (default)"
	@echo "  compile               - Compile Java sources"
	@echo "  run-server            - Run server with default settings"
	@echo "  run-server-custom     - Run server with custom parameters"
	@echo "  run-client            - Run test client"
	@echo "  run-server-at-least-once - Run server with at-least-once semantics"
	@echo "  run-server-with-drops - Run server with 10% message drop simulation"
	@echo "  test-semantics        - Test call semantics functionality"
	@echo "  clean                 - Remove compiled files"
	@echo "  distclean             - Remove all generated files"
	@echo "  help                  - Show this help message"
	@echo ""
	@echo "Server command line options:"
	@echo "  -p, --port <port>        Server port (default: 8888)"
	@echo "  -s, --semantics <type>   Call semantics: at-least-once or at-most-once"
	@echo "  -t, --timeout <ms>       Request timeout in milliseconds"
	@echo "  -d, --drop <probability> Message drop probability 0.0-1.0"
	@echo "  -h, --help               Show help message"

# Phony targets
.PHONY: all compile run-server run-server-custom run-client run-server-at-least-once run-server-with-drops test-semantics clean distclean help



