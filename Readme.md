# Java Coding Exercises Repository

Welcome to my repository for various Java coding exercises and standalone application samples. This collection focuses on implementing best practices in **application design, clean code, build management (Gradle), and common enterprise patterns**—not data structures and algorithms (DSA).

Each sample application is structured as an independent Gradle module, ensuring a clean separation of concerns and a reproducible build process.

---

## Project Structure & Quick Start

This repository uses a **Gradle Multi-Module Project** setup. The root project (`java-apps`) coordinates the build for several independent sample applications.
### 1. Requirements

* **Java 17+** (or the version specified in the project's `build.gradle`)
* **Gradle Wrapper:** The repository includes the Gradle wrapper (`gradlew`), so no manual Gradle installation is required.

### 2. How to Run a Sample App

You can run any application directly from the root directory using the Gradle Wrapper (`./gradlew`):

| Module | Description | Command to Build | Command to Run |
| :--- | :--- | :--- | :--- |
| `simple-query-engine` | A small application demonstrating a custom, in-memory query engine for object collections. | `./gradlew :simple-query-engine:build` | `./gradlew :simple-query-engine:run` |
| `in-memory-cache` | A reusable, thread-safe library module providing a simple key-value cache implementation. | `./gradlew :in-memory-cache:build` | *(Library only, no run task)* |
| **[Add New Module Here]** | A brief explanation of the application's purpose. | `./gradlew :[module-name]:build` | (Optional run command) |

### 3. Build & Test All Modules

To build and run tests for *all* projects in the repository:

```bash
# Clean all previous build outputs
./gradlew clean

# Build and run tests for all modules
./gradlew build