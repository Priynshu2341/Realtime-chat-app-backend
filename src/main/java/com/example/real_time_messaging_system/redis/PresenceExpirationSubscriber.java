package com.example.real_time_messaging_system.redis;

import com.example.real_time_messaging_system.dto.PresenceEvent;
import com.example.real_time_messaging_system.entity.OnlineStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@RequiredArgsConstructor
@Component
@Slf4j
public class PresenceExpirationSubscriber implements MessageListener {

    private final PresencePublisher presencePublisher;

    @Override
    public void onMessage(Message message, byte @Nullable [] pattern) {

        String expiredKey = new String(message.getBody(),
                StandardCharsets.UTF_8);

        if(expiredKey.startsWith("presence:online:")) {
            String email = expiredKey.replace("presence:online:", "");
            log.info("Presence key expired for {}. Broadcasting OFFLINE.", email);
            presencePublisher.publish(new PresenceEvent(email, OnlineStatus.OFFLINE));

        }
    }
}
