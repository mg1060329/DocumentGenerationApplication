# Document Generation System

A production-ready, generic **async document generation system** built with **Spring Boot**, **PostgreSQL**, and **RabbitMQ**.

Generates **PDF** and **Excel** files from database-stored templates and dynamic data.

---

## Tech Stack

| Component       | Technology                        |
|----------------|-----------------------------------|
| Backend         | Spring Boot 3.2, Java 17          |
| Database        | PostgreSQL + Flyway (migrations)  |
| Message Queue   | RabbitMQ (async processing)       |
| PDF Generation  | Thymeleaf + OpenHTMLtoPDF         |
| Excel Generation| Apache POI                        |
| Build Tool      | Maven                             |

---

## Project Structure

```
src/main/java/com/docgen/
├── DocumentGenerationApplication.java   # Main entry point
├── config/
│   └── RabbitMQConfig.java              # RabbitMQ queues, exchange, bindings
├── controller/
│   ├── TemplateController.java          # GET /api/templates
│   ├── DocumentDataController.java      # GET /api/data
│   └── GenerationController.java        # POST /api/generate
├── service/
│   ├── TemplateService.java             # Interface
│   ├── DocumentDataService.java         # Interface
│   ├── GenerationService.java           # Interface
│   └── impl/
│       ├── TemplateServiceImpl.java
│       ├── DocumentDataServiceImpl.java
│       ├── GenerationServiceImpl.java   # Pushes job to RabbitMQ
│       ├── PdfGeneratorService.java     # HTML → PDF via OpenHTMLtoPDF
│       └── ExcelGeneratorService.java   # Data → Excel via Apache POI
├── consumer/
│   └── DocumentGenerationConsumer.java  # RabbitMQ listeners (PDF + Excel)
├── entity/
│   ├── Template.java                    # Template DB entity
│   ├── DocumentData.java                # Data DB entity
│   └── GenerationJob.java              # Job tracking DB entity
├── repository/
│   ├── TemplateRepository.java
│   ├── DocumentDataRepository.java
│   └── GenerationJobRepository.java
├── dto/
│   ├── TemplateResponseDto.java
│   ├── DocumentDataResponseDto.java
│   ├── GenerateRequestDto.java
│   ├── GenerateResponseDto.java
│   ├── JobStatusResponseDto.java
│   ├── GenerationJobMessage.java        # RabbitMQ message object
│   └── ApiResponseDto.java             # Generic response wrapper
└── util/
    └── GlobalExceptionHandler.java      # Centralized error handling

src/main/resources/
├── application.properties               # All config
└── db/migration/
    └── V1__init_schema.sql             # DB schema + test data (Flyway)
```

---

## Database Schema

### templates
Stores HTML templates (for PDF) and binary Excel templates.

| Column         | Type      | Description                              |
|---------------|-----------|------------------------------------------|
| id             | UUID      | Primary key                              |
| name           | VARCHAR   | Template display name                    |
| description    | TEXT      | What this template is used for           |
| type           | VARCHAR   | PDF / EXCEL / BOTH                       |
| html_content   | TEXT      | HTML with Thymeleaf variables (for PDF)  |
| excel_content  | BYTEA     | Binary .xlsx content (for Excel)         |
| is_active      | BOOLEAN   | Soft delete flag                         |
| version        | INTEGER   | Template version                         |

### document_data
Stores all test data as JSONB — supports text, numbers, dates, image URLs, nested tables.

| Column     | Type    | Description                         |
|-----------|---------|-------------------------------------|
| id         | UUID    | Primary key                         |
| title      | VARCHAR | Descriptive title of the data record|
| category   | VARCHAR | FEE_RECEIPT / ATTENDANCE / CERTIFICATE / INVOICE |
| data_json  | JSONB   | All document data as JSON           |

### generation_jobs
Tracks all async document generation jobs.

| Column           | Type    | Description                     |
|-----------------|---------|----------------------------------|
| id               | UUID    | Primary key                      |
| template_id      | UUID    | FK → templates                   |
| data_id          | UUID    | FK → document_data               |
| format           | VARCHAR | PDF or EXCEL                     |
| file_name        | VARCHAR | Output file name                 |
| status           | VARCHAR | PENDING / PROCESSING / COMPLETED / FAILED |
| output_file_path | VARCHAR | Path in ./Output directory       |
| error_message    | TEXT    | Error details if FAILED          |

---

## API Endpoints

### Templates

```
GET  /api/templates              → List all active templates (JSON with HTML)
GET  /api/templates/{id}         → Get template by ID
GET  /api/templates/{id}/preview → Preview template as rendered HTML in browser
```

### Document Data

```
GET  /api/data                          → List all data records
GET  /api/data/{id}                     → Get data record by ID
GET  /api/data/category/{category}      → Filter data by category
```

### Generation

```
POST /api/generate                      → Submit generation job (returns 200 OK immediately)
GET  /api/generate/status/{jobId}       → Check job status
```

---

## Generation Flow

```
Step 1: User selects data
        GET /api/data → pick dataId

Step 2: User selects template
        GET /api/templates → pick templateId

Step 3: User selects format
        "PDF" or "EXCEL"

Step 4: Submit generation request
        POST /api/generate
        {
          "dataId": "...",
          "templateId": "...",
          "format": "PDF",
          "fileName": "fee_receipt_rahul"
        }

Step 5: Immediate 200 OK response
        {
          "jobId": "...",
          "status": "PENDING",
          "message": "Job submitted successfully"
        }

Step 6: Background processing (RabbitMQ)
        Consumer picks up job → generates file → saves to ./Output

Step 7: Check status
        GET /api/generate/status/{jobId}
        → PENDING / PROCESSING / COMPLETED (with filePath) / FAILED (with error)
```

---

## RabbitMQ Architecture

```
POST /api/generate
       ↓
 Exchange: document.generation.exchange (Direct)
       ↓                    ↓
 PDF Routing Key      Excel Routing Key
       ↓                    ↓
 pdf.generation.queue  excel.generation.queue
       ↓                    ↓
 PDF Consumer         Excel Consumer
       ↓                    ↓
 ./Output/*.pdf       ./Output/*.xlsx
```

---

## Setup Instructions

### Prerequisites
- Java 17+
- Maven 3.8+
- PostgreSQL 14+
- RabbitMQ 3.x

### 1. Create Database

```sql
CREATE DATABASE docgen_db;
```

### 2. Configure application.properties

```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/docgen_db
spring.datasource.username=YOUR_USERNAME
spring.datasource.password=YOUR_PASSWORD

spring.rabbitmq.host=localhost
spring.rabbitmq.username=guest
spring.rabbitmq.password=guest
```

### 3. Run Application

```bash
mvn spring-boot:run
```

Flyway will automatically:
- Create all tables
- Insert test data (4 templates + 4 data records)

### 4. Output Directory

Generated files are saved to:
```
./Output/
```
This directory is created automatically on first generation.

---

## Test Data (Pre-loaded)

| Category      | Title                                          |
|--------------|------------------------------------------------|
| FEE_RECEIPT   | Fee Receipt - Rahul Sharma (2024-25)           |
| ATTENDANCE    | Attendance Sheet - Mathematics - January 2025  |
| CERTIFICATE   | Achievement Certificate - Priya Singh          |
| INVOICE       | Invoice - TechSoft Solutions - INV-2025-001    |

---

## Sample API Usage (Postman)

### Submit PDF Generation

```http
POST http://localhost:8080/api/generate
Content-Type: application/json

{
  "dataId": "b2c3d4e5-0001-0001-0001-000000000001",
  "templateId": "a1b2c3d4-0001-0001-0001-000000000001",
  "format": "PDF",
  "fileName": "fee_receipt_rahul_jan2025"
}
```

### Preview Template in Browser

```
http://localhost:8080/api/templates/a1b2c3d4-0001-0001-0001-000000000001/preview
```

---

## Adding New Templates

1. Create HTML template with Thymeleaf variables:
   ```html
   <p th:text="${customerName}">Name</p>
   <tr th:each="item : ${items}">...</tr>
   ```

2. Insert into `templates` table (html_content column)

3. Insert test data into `document_data` table with matching JSON keys

---
