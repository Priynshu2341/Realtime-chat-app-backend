package com.example.real_time_messaging_system.security;

import com.example.real_time_messaging_system.entity.OAuthProvider;
import com.example.real_time_messaging_system.entity.User;
import com.example.real_time_messaging_system.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class CustomOAuth2Service extends DefaultOAuth2UserService {

    private final UserRepository userRepository;

    @Override
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {

        OAuth2User oAuth2User = super.loadUser(userRequest);

        String email = oAuth2User.getAttribute("email");
        if (email == null) {
            email = oAuth2User.getAttribute("login") + "@github.com";
        }
        String finalEmail = email;

        User user = userRepository.findByEmail(email).orElseGet(() -> {
            User newUser = User
                    .builder()
                    .email(finalEmail)
                    .createdAt(LocalDateTime.now())
                    .firstName(oAuth2User.getAttribute("name"))
                    .lastName("")
                    .password(null)
                    .provider(OAuthProvider.GITHUB)
                    .build();

            return userRepository.save(newUser);
        });

        return oAuth2User;
    }
}
