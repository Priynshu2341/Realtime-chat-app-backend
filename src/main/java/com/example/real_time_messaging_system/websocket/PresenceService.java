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

    private final Map<String,String> localSessions = new ConcurrentHashMap<>();


    public String getPresenceKey(String email,String sessionId) {
        return "presence:" + email + ":" + sessionId;
    }

    public boolean isUserOnline(String email) {
        ScanOptions opts = ScanOptions.scanOptions().match("presence:" + email + ":*").count(100).build();
        try(Cursor<String> cursor = stringRedisTemplate.scan(opts)){
            return cursor.hasNext();
        }
    }



    @EventListener
    public void handleSessionConnected(SessionConnectedEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        Principal user = accessor.getUser();
        if (user == null) return;
        String email = user.getName();
        String sessionId = accessor.getSessionId();

        boolean wasOffline = !isUserOnline(email);
        localSessions.put(sessionId,email);

        stringRedisTemplate.opsForValue().set(getPresenceKey(email,sessionId),"1",PRESENCE_TTL);

        if (wasOffline) {
            presencePublisher.publish(new PresenceEvent(email,OnlineStatus.ONLINE));
            eventPublisher.publishEvent(new UserOnlineEvent(email));
        }


    }
    @EventListener
    public void handleSessionDisconnect(SessionDisconnectEvent event) {
         String sessionId = event.getSessionId();
         String email = localSessions.remove(sessionId);
        if (email == null && event.getUser() != null) email = event.getUser().getName();
        if (email == null) return;

        stringRedisTemplate.delete(getPresenceKey(email, sessionId));
        if (!isUserOnline(email)) {
            presencePublisher.publish(new PresenceEvent(email, OnlineStatus.OFFLINE));
        }


    }

    @Scheduled(fixedRate = 15000)
    public void refreshPresenceTTL(){
       localSessions.forEach((sessionId,email) -> {
               stringRedisTemplate.expire(getPresenceKey(email,sessionId), PRESENCE_TTL);
                   log.info("Presence refreshed for {} session {}", email, sessionId);
       }

       );
    }

    @PreDestroy
    public void cleanup() {
        localSessions.forEach((sessionId, email) -> {
                stringRedisTemplate.delete(getPresenceKey(email, sessionId));

        });

    }

}
