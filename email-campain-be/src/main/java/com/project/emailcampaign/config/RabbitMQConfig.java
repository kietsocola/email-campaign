package com.project.emailcampaign.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ Configuration with separated queues for new emails and retries.
 *
 * Architecture:
 * - email.send.new: Queue for new emails (from fanout)
 * - email.send.retry: Queue for retry emails (with delay)
 * - email.dead_letter: Queue for permanently failed emails
 *
 * This separation ensures:
 * 1. New emails don't get blocked by retry storm
 * 2. Different concurrency for new vs retry (7 vs 3 workers)
 * 3. Priority control: new emails processed faster
 */
@Configuration
@EnableRabbit
public class RabbitMQConfig {

    @Value("${rabbitmq.exchanges.email}")
    private String emailExchange;

    @Value("${rabbitmq.queues.campaign-created}")
    private String campaignCreatedQueue;

    @Value("${rabbitmq.queues.email-send-new:email.send.new}")
    private String emailSendNewQueue;

    @Value("${rabbitmq.queues.email-send-retry:email.send.retry}")
    private String emailSendRetryQueue;

    @Value("${rabbitmq.queues.email-dead-letter}")
    private String emailDeadLetterQueue;

    // ============= Exchanges =============

    @Bean
    public TopicExchange emailExchange() {
        return new TopicExchange(emailExchange);
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange("email_dlx");
    }

    // ============= Queues =============

    /**
     * Queue for campaign created events (triggers fanout).
     */
    @Bean
    public Queue campaignCreatedQueue() {
        return QueueBuilder.durable(campaignCreatedQueue).build();
    }

    /**
     * Queue for NEW emails (from fanout).
     * Higher priority, more workers.
     */
    @Bean
    public Queue emailSendNewQueue() {
        return QueueBuilder.durable(emailSendNewQueue)
            .withArgument("x-max-priority", 10)  // Enable priority
            .build();
    }

    /**
     * Queue for RETRY emails.
     * Lower priority, fewer workers to avoid overwhelming system.
     *
     * Note: We no longer use TTL here. Delay is handled by
     * the sender using message properties with delayed message plugin,
     * or by scheduled retry processor.
     */
    @Bean
    public Queue emailSendRetryQueue() {
        return QueueBuilder.durable(emailSendRetryQueue)
            .withArgument("x-max-priority", 5)  // Lower priority than new
            .build();
    }

    /**
     * Dead Letter Queue for permanently failed emails.
     */
    @Bean
    public Queue emailDeadLetterQueue() {
        return QueueBuilder.durable(emailDeadLetterQueue).build();
    }

    // ============= Bindings =============

    @Bean
    public Binding campaignCreatedBinding() {
        return BindingBuilder
            .bind(campaignCreatedQueue())
            .to(emailExchange())
            .with("campaign.created");
    }

    /**
     * Binding for new emails.
     */
    @Bean
    public Binding emailSendNewBinding() {
        return BindingBuilder
            .bind(emailSendNewQueue())
            .to(emailExchange())
            .with("email.send.new");
    }

    /**
     * Backward compatibility: also bind to old routing key.
     */
    @Bean
    public Binding emailSendLegacyBinding() {
        return BindingBuilder
            .bind(emailSendNewQueue())
            .to(emailExchange())
            .with("email.send");
    }

    /**
     * Binding for retry emails.
     */
    @Bean
    public Binding emailSendRetryBinding() {
        return BindingBuilder
            .bind(emailSendRetryQueue())
            .to(emailExchange())
            .with("email.send.retry");
    }

    /**
     * Binding for failed emails to DLQ.
     */
    @Bean
    public Binding emailFailedBinding() {
        return BindingBuilder
            .bind(emailDeadLetterQueue())
            .to(emailExchange())
            .with("email.failed");
    }

    @Bean
    public Binding deadLetterBinding() {
        return BindingBuilder
            .bind(emailDeadLetterQueue())
            .to(deadLetterExchange())
            .with("email.failed");
    }

    // ============= Message Converter =============

    @Bean
    public MessageConverter jsonMessageConverter() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return new Jackson2JsonMessageConverter(objectMapper);
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(jsonMessageConverter());
        return template;
    }

    @Bean
    public SimpleRabbitListenerContainerFactory rabbitListenerContainerFactory(
            ConnectionFactory connectionFactory) {
        SimpleRabbitListenerContainerFactory factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connectionFactory);
        factory.setMessageConverter(jsonMessageConverter());
        return factory;
    }
}
