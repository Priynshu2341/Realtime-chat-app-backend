package com.example.real_time_messaging_system.redis;

import com.example.real_time_messaging_system.dto.PresenceEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class PresenceSubscriber {

    private final ObjectMapper objectMapper;
    private final SimpMessagingTemplate simpMessagingTemplate;

    public void handle(String message) {
        try {
            log.info("Redis presence message received: {}", message);

            PresenceEvent event =
                    objectMapper.readValue(message, PresenceEvent.class);

            log.info("Broadcasting presence event: {}", event);

            simpMessagingTemplate.convertAndSend(
                    "/topic/presence",
                    event
            );

            log.info("Presence event broadcast successfully");

        } catch (Exception e) {
            log.error("Failed to process Redis presence event", e);
        }
    }
}
