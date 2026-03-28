package com.docgen.config;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ Configuration for async document generation.
 *
 * Architecture:
 * - One exchange (direct) routes messages to PDF or Excel queue based on routing key
 * - PDF queue: handles PDF generation jobs
 * - Excel queue: handles Excel generation jobs
 *
 * Flow:
 * API Request → 200 OK returned → Job pushed to queue → Consumer processes → File saved to ./Output
 */
@Configuration
public class RabbitMQConfig {

    @Value("${rabbitmq.queue.pdf}")
    private String pdfQueue;

    @Value("${rabbitmq.queue.excel}")
    private String excelQueue;

    @Value("${rabbitmq.exchange}")
    private String exchange;

    @Value("${rabbitmq.routing.key.pdf}")
    private String pdfRoutingKey;

    @Value("${rabbitmq.routing.key.excel}")
    private String excelRoutingKey;

    // ============================================
    // Queue Declarations
    // ============================================

    /** Queue for PDF generation jobs */
    @Bean
    public Queue pdfQueue() {
        return QueueBuilder.durable(pdfQueue).build();
    }

    /** Queue for Excel generation jobs */
    @Bean
    public Queue excelQueue() {
        return QueueBuilder.durable(excelQueue).build();
    }

    // ============================================
    // Exchange Declaration
    // ============================================

    /** Direct exchange — routes messages to correct queue based on routing key */
    @Bean
    public DirectExchange documentExchange() {
        return new DirectExchange(exchange);
    }

    // ============================================
    // Bindings — Connect Queues to Exchange
    // ============================================

    /** Bind PDF queue to exchange with PDF routing key */
    @Bean
    public Binding pdfBinding(Queue pdfQueue, DirectExchange documentExchange) {
        return BindingBuilder
                .bind(pdfQueue)
                .to(documentExchange)
                .with(pdfRoutingKey);
    }

    /** Bind Excel queue to exchange with Excel routing key */
    @Bean
    public Binding excelBinding(Queue excelQueue, DirectExchange documentExchange) {
        return BindingBuilder
                .bind(excelQueue)
                .to(documentExchange)
                .with(excelRoutingKey);
    }

    // ============================================
    // Message Converter — Use JSON serialization
    // ============================================

    /** Convert messages to/from JSON format for easy object passing */
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    /** Configure RabbitTemplate to use JSON message converter */
    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(jsonMessageConverter());
        return template;
    }
}
