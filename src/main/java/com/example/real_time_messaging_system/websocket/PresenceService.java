package com.example.real_time_messaging_system.websocket;

import com.example.real_time_messaging_system.dto.PresenceEvent;
import com.example.real_time_messaging_system.dto.UserOnlineEvent;
import com.example.real_time_messaging_system.entity.OnlineStatus;
import com.example.real_time_messaging_system.redis.PresencePublisher;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.data.redis.core.Cursor;
import org.springframework.data.redis.core.ScanOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;
import java.security.Principal;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;


@Service
@RequiredArgsConstructor
@Slf4j
public class PresenceService {


    public static final Duration PRESENCE_TTL = Duration.ofSeconds(30);

    private final ApplicationEventPublisher eventPublisher;
    private final PresencePublisher presencePublisher;
    private final StringRedisTemplate stringRedisTemplate;


    public String getOnlineKey(String email) {
        return "presence:online:" + email;
    }

    public boolean isUserOnline(String email) {
        return Boolean.TRUE.equals(stringRedisTemplate.hasKey(getOnlineKey(email)));
    }

    @EventListener
    public void handleSessionConnected(SessionConnectedEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        Principal user = accessor.getUser();
        if (user == null) return;

        String email = user.getName();


        Long count = stringRedisTemplate.opsForValue().increment(getOnlineKey(email));


        stringRedisTemplate.expire(getOnlineKey(email), PRESENCE_TTL);

        log.info("User {} connected. Active sessions: {}", email, count);


        if (count != null && count == 1) {
            presencePublisher.publish(new PresenceEvent(email, OnlineStatus.ONLINE));
            eventPublisher.publishEvent(new UserOnlineEvent(email));
        }
    }

    @EventListener
    public void handleSessionDisconnect(SessionDisconnectEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        Principal user = accessor.getUser();
        if (user == null) return;

        String email = user.getName();
        String key = getOnlineKey(email);

        // 1. Check if the key actually exists (prevents negative counter corruption)
        Boolean hasKey = stringRedisTemplate.hasKey(key);
        if (Boolean.FALSE.equals(hasKey)) {
            log.warn("Disconnect for {} but key already gone (duplicate event)", email);
            return;
        }

        // 2. Only decrement if the key exists
        Long count = stringRedisTemplate.opsForValue().decrement(key);
        log.info("User {} disconnected. Remaining sessions: {}", email, count);

        // 3. Only publish OFFLINE when the LAST session closes
        if (count != null && count <= 0) {
            stringRedisTemplate.delete(key);
            presencePublisher.publish(new PresenceEvent(email, OnlineStatus.OFFLINE));
            log.info("Published OFFLINE for {}", email);
        }
    }


    public void heartbeat(String email) {
        if (isUserOnline(email)) {
            stringRedisTemplate.expire(getOnlineKey(email), PRESENCE_TTL);
            log.info("Heartbeat received, TTL refreshed for {}", email);
        }
    }



    @PreDestroy
    public void cleanupOnShutdown() {
        log.info("Application shutting down. Cleaning up all presence keys...");
        try {
            ScanOptions opts = ScanOptions.scanOptions().match("presence:online:*").count(100).build();
            try (Cursor<String> cursor = stringRedisTemplate.scan(opts)) {
                while (cursor.hasNext()) {
                    stringRedisTemplate.delete(cursor.next());
                }
            }
            log.info("Presence cleanup complete.");
        } catch (Exception e) {
            log.error("Failed to clean up presence keys on shutdown", e);
        }
    }
}