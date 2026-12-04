package com.example.real_time_messaging_system.controller;


import com.example.real_time_messaging_system.websocket.PresenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.stereotype.Controller;

import java.security.Principal;

@Controller
@RequiredArgsConstructor
public class HeartbeatController {

    private final PresenceService presenceService;

    @MessageMapping("/heartbeat")
    public void handleHeartbeat(Principal principal) {
        if(principal != null) {
            presenceService.heartbeat(principal.getName());
        }
    }
}
