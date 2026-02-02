package com.bareun.contract.contracts.service;

import com.bareun.contract.contracts.dto.AnalysisRequestMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class AnalysisMessageProducer {

    private final RabbitTemplate rabbitTemplate;

    @Value("${app.rabbit.exchange}")
    private String exchangeName;

    @Value("${app.rabbit.routing-key}")
    private String routingKey;

    public void send(AnalysisRequestMessage message) {
        rabbitTemplate.convertAndSend(exchangeName, routingKey, message);
    }

    public void send(AnalysisRequestMessage message, Map<String, Object> headers) {
        rabbitTemplate.convertAndSend(exchangeName, routingKey, message, msg -> {
            headers.forEach((k, v) -> msg.getMessageProperties().setHeader(k, v));
            return msg;
        });
    }
}
