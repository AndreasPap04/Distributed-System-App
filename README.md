# Distributed efood System

A distributed Java application inspired by a food delivery platform (efood-style), built with a **Master–Worker–Reducer** architecture for handling store requests, searches, and sales statistics.

> Project developed as part of the **Distributed Systems** course.

---

## Architecture & Project Structure

```text
efood/
├── compile.bat                           # Compilation script for Windows
└── src/
    ├── com/example/efood/
    │   ├── Request.java                  # Request model
    │   ├── Response.java                 # Response model
    │   ├── client/
    │   │   └── DummyClientApp.java       # Client application (console/test client)
    │   ├── manager/
    │   │   └── ManagerConsoleApp.java    # Store manager console application
    │   ├── master/
    │   │   ├── MasterServer.java         # Central Master server
    │   │   ├── MasterClientHandler.java  # Handles connections/requests on the Master
    │   │   └── HeartbeatManager.java     # Node availability monitoring (heartbeats)
    │   ├── worker/
    │   │   ├── WorkerServer.java         # Worker node (accepts a port argument)
    │   │   └── WorkerRequestHandler.java # Request processing on each Worker
    │   ├── reduce/
    │   │   ├── ReducerServer.java        # Reducer server (aggregates partial results)
    │   │   ├── ReducerHandler.java       # Result aggregation handling on the Reducer
    │   │   ├── ReducerInitMessage.java   # Reducer initialization message
    │   │   ├── PartialSalesResult.java   # Partial sales result model
    │   │   └── PartialSearchResult.java  # Partial search result model
    │   ├── model/
    │   │   ├── Product.java              # Product model
    │   │   └── Store.java                # Store model
    │   └── util/
    │       ├── HashUtil.java             # Hashing utilities (worker partitioning)
    │       └── JSONReader.java           # JSON parser for store data files
    └── resources/
        └── stores/
            ├── PizzaFun.json
            ├── SaladMinus.json
            └── store1.json
```

---

## Prerequisites

- **Java Development Kit (JDK) 21** (tested with `21.0.7`)
- No external build tool (Maven/Gradle) is required; the project compiles directly with `javac`.

---

## Compilation

### Windows (`compile.bat`)
Rename `Compile.txt` to `compile.bat` in the project root directory and run it (double-click or execute from Command Prompt):

```bat
@echo off
cd /d "%~dp0"

echo Cleaning output...
rmdir /s /q out

echo Compiling Java sources...
javac -d out ^
src/com/example/efood/model/*.java ^
src/com/example/efood/util/*.java ^
src/com/example/efood/*.java ^
src/com/example/efood/master/*.java ^
src/com/example/efood/worker/*.java ^
src/com/example/efood/client/*.java ^
src/com/example/efood/manager/*.java ^
src/com/example/efood/reduce/*.java

echo Done!
pause
```

### Linux / macOS / Terminal
From the project root directory:

```bash
rm -rf out && mkdir -p out
javac -d out \
  src/com/example/efood/model/*.java \
  src/com/example/efood/util/*.java \
  src/com/example/efood/*.java \
  src/com/example/efood/master/*.java \
  src/com/example/efood/worker/*.java \
  src/com/example/efood/client/*.java \
  src/com/example/efood/manager/*.java \
  src/com/example/efood/reduce/*.java
```

---

## Running the Application

Open a separate terminal (Command Prompt / PowerShell / Terminal) in the project root directory for each process and start the components in the following order:

### 1. Master Server
```bash
java -cp .\out com.example.efood.master.MasterServer 3
```
The argument `3` specifies the **number of primary workers** expected by the Master Server.

### 2. Worker Servers
Start the worker nodes in separate terminals, passing each worker's port as an argument (the first three act as the primary workers and the fourth as the replica):
```bash
java -cp .\out com.example.efood.worker.WorkerServer 9001
java -cp .\out com.example.efood.worker.WorkerServer 9002
java -cp .\out com.example.efood.worker.WorkerServer 9003
java -cp .\out com.example.efood.worker.WorkerServer 9004   # Replica worker
```

### 3. Reducer Server
```bash
java -cp .\out com.example.efood.reduce.ReducerServer
```

### 4. Manager Application
```bash
java -cp .\out com.example.efood.manager.ManagerConsoleApp
```

### 5. Client Application
```bash
java -cp .\out com.example.efood.client.DummyClientApp
```

> **Note for Linux / macOS:** Replace `.\out` with `./out` in the commands above.

---

## Sample Store Data

To load stores through the manager application, use the JSON files located under `src/resources/stores/`:

- `src/resources/stores/PizzaFun.json`
- `src/resources/stores/SaladMinus.json`
- `src/resources/stores/store1.json`

---

## Features

- **Manager (`ManagerConsoleApp`):** Load stores from JSON files and manage products/sales.
- **Client (`DummyClientApp`):** Send search requests and place orders.
- **Distributed Processing:** Partition workload across `WorkerServer` nodes using `HashUtil`, and aggregate partial results (`PartialSearchResult`, `PartialSalesResult`) via `ReducerServer`.
- **Fault Tolerance:** Monitor node availability through `HeartbeatManager`.