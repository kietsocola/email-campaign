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

@Configuration
@EnableRabbit
public class RabbitMQConfig {
    
    @Value("${rabbitmq.exchanges.email}")
    private String emailExchange;
    
    @Value("${rabbitmq.queues.campaign-created}")
    private String campaignCreatedQueue;
    
    @Value("${rabbitmq.queues.email-send}")
    private String emailSendQueue;
    
    @Value("${rabbitmq.queues.email-retry}")
    private String emailRetryQueue;
    
    @Value("${rabbitmq.queues.email-dead-letter}")
    private String emailDeadLetterQueue;
    
    // Exchange
    @Bean
    public TopicExchange emailExchange() {
        return new TopicExchange(emailExchange);
    }
    
    // Dead Letter Exchange
    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange("email_dlx");
    }
    
    // Queues
    @Bean
    public Queue campaignCreatedQueue() {
        return QueueBuilder.durable(campaignCreatedQueue).build();
    }
    
    @Bean
    public Queue emailSendQueue() {
        return QueueBuilder.durable(emailSendQueue)
            .withArgument("x-dead-letter-exchange", "email_dlx")
            .withArgument("x-dead-letter-routing-key", "email.retry")
            .build();
    }
    
    @Bean
    public Queue emailRetryQueue() {
        return QueueBuilder.durable(emailRetryQueue)
            .withArgument("x-message-ttl", 60000) // 1 minute
            .withArgument("x-dead-letter-exchange", emailExchange)
            .withArgument("x-dead-letter-routing-key", "email.send")
            .build();
    }
    
    @Bean
    public Queue emailDeadLetterQueue() {
        return QueueBuilder.durable(emailDeadLetterQueue).build();
    }
    
    // Bindings
    @Bean
    public Binding campaignCreatedBinding() {
        return BindingBuilder
            .bind(campaignCreatedQueue())
            .to(emailExchange())
            .with("campaign.created");
    }
    
    @Bean
    public Binding emailSendBinding() {
        return BindingBuilder
            .bind(emailSendQueue())
            .to(emailExchange())
            .with("email.send");
    }
    
    @Bean
    public Binding emailRetryBinding() {
        return BindingBuilder
            .bind(emailRetryQueue())
            .to(emailExchange())
            .with("email.retry");
    }
    
    @Bean
    public Binding deadLetterBinding() {
        return BindingBuilder
            .bind(emailDeadLetterQueue())
            .to(deadLetterExchange())
            .with("email.failed");
    }

    // Binding for failed emails from main exchange
    @Bean
    public Binding emailFailedBinding() {
        return BindingBuilder
            .bind(emailDeadLetterQueue())
            .to(emailExchange())
            .with("email.failed");
    }
    
    // Message Converter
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