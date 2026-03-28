package com.docgen;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Main entry point for the Document Generation System.
 * This system supports async PDF and Excel generation using RabbitMQ.
 */
@SpringBootApplication
public class DocumentGenerationApplication {

    public static void main(String[] args) {
        SpringApplication.run(DocumentGenerationApplication.class, args);
    }
}
