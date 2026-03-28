-- ============================================
-- V1__init_schema.sql
-- Initial Database Schema for Document Generation System
-- ============================================

CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- ============================================
-- TABLE: templates
-- Only stores METADATA + FILE PATH (not content)
-- Actual template files live in classpath:templates/pdf/ and classpath:templates/excel/
-- ============================================
CREATE TABLE templates (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    name VARCHAR(255) NOT NULL,
    description TEXT,
    type VARCHAR(20) NOT NULL,                  -- PDF / EXCEL / BOTH
    template_path VARCHAR(500) NOT NULL,        -- Relative path: "pdf/fee-receipt.html"
    thumbnail_url VARCHAR(500),
    is_active BOOLEAN DEFAULT TRUE,
    version INTEGER DEFAULT 1,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- ============================================
-- TABLE: document_data
-- ============================================
CREATE TABLE document_data (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    title VARCHAR(255) NOT NULL,
    category VARCHAR(100) NOT NULL,
    data_json JSONB NOT NULL,
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- ============================================
-- TABLE: generation_jobs
-- ============================================
CREATE TABLE generation_jobs (
    id UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    template_id UUID NOT NULL REFERENCES templates(id),
    data_id UUID NOT NULL REFERENCES document_data(id),
    format VARCHAR(10) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    status VARCHAR(20) DEFAULT 'PENDING',
    output_file_path VARCHAR(500),
    error_message TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_templates_type ON templates(type);
CREATE INDEX idx_templates_is_active ON templates(is_active);
CREATE INDEX idx_document_data_category ON document_data(category);
CREATE INDEX idx_generation_jobs_status ON generation_jobs(status);
CREATE INDEX idx_generation_jobs_template_id ON generation_jobs(template_id);

-- ============================================
-- TEST DATA: Templates (only path stored, no HTML content in DB)
-- ============================================
INSERT INTO templates (id, name, description, type, template_path) VALUES
    ('a1b2c3d4-0001-0001-0001-000000000001', 'Fee Receipt',            'Student fee receipt with logo and payment details',           'PDF',   'pdf/fee-receipt.html'),
    ('a1b2c3d4-0002-0002-0002-000000000002', 'Attendance Sheet',       'Monthly attendance report with percentage calculation',        'PDF',   'pdf/attendance.html'),
    ('a1b2c3d4-0003-0003-0003-000000000003', 'Achievement Certificate','Certificate with decorative border and signatures',           'PDF',   'pdf/certificate.html'),
    ('a1b2c3d4-0004-0004-0004-000000000004', 'Invoice',                'Generic invoice for products/services with tax calculation',  'BOTH',  'pdf/invoice.html'),
    ('a1b2c3d4-0005-0005-0005-000000000005', 'Invoice Excel',          'Invoice in Excel format with auto-calculated totals',         'EXCEL', 'excel/invoice.xlsx');

-- ============================================
-- TEST DATA: document_data
-- ============================================
INSERT INTO document_data (id, title, category, data_json) VALUES (
    'b2c3d4e5-0001-0001-0001-000000000001',
    'Fee Receipt - Rahul Sharma (2024-25)',
    'FEE_RECEIPT',
    '{
        "institutionName": "Sunrise Public School",
        "institutionAddress": "123 Education Lane, New Delhi - 110001",
        "institutionContact": "Tel: 011-12345678 | Email: info@sunriseschool.com",
        "institutionLogo": "https://via.placeholder.com/80x80/4A90D9/FFFFFF?text=SPS",
        "receiptNo": "FEE-2024-001",
        "receiptDate": "15 January 2025",
        "studentName": "Rahul Sharma",
        "studentId": "STU-2024-001",
        "className": "Class 10 - Section A",
        "academicYear": "2024-2025",
        "paymentMode": "Online Transfer",
        "paymentStatus": "PAID",
        "feeItems": [
            {"description": "Tuition Fee", "amount": "Rs. 8,000.00"},
            {"description": "Library Fee", "amount": "Rs. 500.00"},
            {"description": "Sports Fee", "amount": "Rs. 300.00"},
            {"description": "Computer Lab Fee", "amount": "Rs. 700.00"}
        ],
        "totalAmount": "Rs. 9,500.00"
    }'
);

INSERT INTO document_data (id, title, category, data_json) VALUES (
    'b2c3d4e5-0002-0002-0002-000000000002',
    'Attendance Sheet - Mathematics - January 2025',
    'ATTENDANCE',
    '{
        "institutionName": "Sunrise Public School",
        "monthYear": "January 2025",
        "className": "Class 10 - Section A",
        "subjectName": "Mathematics",
        "teacherName": "Mr. Amit Kumar",
        "totalClasses": 22,
        "generatedDate": "31 January 2025",
        "students": [
            {"studentId": "STU-001", "studentName": "Rahul Sharma",  "presentDays": 20, "absentDays": 2,  "percentage": 90.9},
            {"studentId": "STU-002", "studentName": "Priya Singh",   "presentDays": 22, "absentDays": 0,  "percentage": 100.0},
            {"studentId": "STU-003", "studentName": "Amit Verma",    "presentDays": 15, "absentDays": 7,  "percentage": 68.2},
            {"studentId": "STU-004", "studentName": "Neha Gupta",    "presentDays": 18, "absentDays": 4,  "percentage": 81.8},
            {"studentId": "STU-005", "studentName": "Ravi Kumar",    "presentDays": 12, "absentDays": 10, "percentage": 54.5}
        ]
    }'
);

INSERT INTO document_data (id, title, category, data_json) VALUES (
    'b2c3d4e5-0003-0003-0003-000000000003',
    'Achievement Certificate - Priya Singh',
    'CERTIFICATE',
    '{
        "institutionName": "Sunrise Public School",
        "institutionLogo": "https://via.placeholder.com/80x80/c8a951/FFFFFF?text=SPS",
        "recipientName": "Priya Singh",
        "achievementText": "For outstanding academic performance and securing First Position in the Annual Examination for the academic year 2024-2025.",
        "awardDate": "15 March 2025",
        "principalName": "Dr. Sunita Mehta",
        "authorityName": "Mr. Rajesh Sharma",
        "authorityTitle": "Academic Director"
    }'
);

INSERT INTO document_data (id, title, category, data_json) VALUES (
    'b2c3d4e5-0004-0004-0004-000000000004',
    'Invoice - TechSoft Solutions - INV-2025-001',
    'INVOICE',
    '{
        "companyName": "TechSoft Solutions Pvt. Ltd.",
        "companyAddress": "456 Tech Park, Bangalore - 560001",
        "companyEmail": "billing@techsoft.com",
        "companyPhone": "+91-9876543210",
        "invoiceNo": "INV-2025-001",
        "invoiceDate": "20 March 2025",
        "dueDate": "19 April 2025",
        "clientName": "ABC Enterprises",
        "clientAddress": "789 Business Hub, Mumbai - 400001",
        "clientEmail": "accounts@abcenterprises.com",
        "items": [
            {"description": "Web Application Development", "quantity": 1, "unitPrice": "Rs. 50,000.00", "total": "Rs. 50,000.00"},
            {"description": "UI/UX Design Services",       "quantity": 1, "unitPrice": "Rs. 20,000.00", "total": "Rs. 20,000.00"},
            {"description": "API Integration (hours)",     "quantity": 10,"unitPrice": "Rs. 2,500.00",  "total": "Rs. 25,000.00"},
            {"description": "Cloud Deployment and Setup",  "quantity": 1, "unitPrice": "Rs. 5,000.00",  "total": "Rs. 5,000.00"}
        ],
        "subtotal": "Rs. 1,00,000.00",
        "tax": "Rs. 18,000.00",
        "discount": "Rs. 5,000.00",
        "grandTotal": "Rs. 1,13,000.00",
        "notes": "Payment due within 30 days. Bank transfer preferred."
    }'
);
