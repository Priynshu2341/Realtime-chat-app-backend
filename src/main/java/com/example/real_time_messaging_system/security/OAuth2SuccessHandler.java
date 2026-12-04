package com.example.real_time_messaging_system.security;

import com.example.real_time_messaging_system.entity.User;
import com.example.real_time_messaging_system.repository.UserRepository;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Service;

import java.io.IOException;

@Service
@RequiredArgsConstructor
@Slf4j
public class OAuth2SuccessHandler implements AuthenticationSuccessHandler {

    @Value("${FRONTEND_URL}")
    private String frontendUrl;

    private final CustomUserDetailsService customUserDetailsService;
    private final JwtUtility jwtUtility;
    private final UserRepository userRepository;


    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication) throws IOException, ServletException {
        OAuth2User oAuth2User = (OAuth2User) authentication.getPrincipal();
        if (oAuth2User != null) {
            String email = oAuth2User.getAttribute("email");
            if(email == null) {
                email = oAuth2User.getAttribute("login") + "@github.com";
            }
            try {
                User userEntity = userRepository.findByEmail(email).orElseThrow(() -> new UsernameNotFoundException("User not found"));
                UserDetails user = customUserDetailsService.loadUserByUsername(email);
                Long userID = userEntity.getUserId();

                String accessToken = jwtUtility.createAccessToken(user);
                String refreshToken = jwtUtility.createRefreshToken(user);

                String redirect = frontendUrl + "/oauth/callback" +
                        "?accessToken=" + accessToken +
                        "&refreshToken=" + refreshToken +
                        "&userId=" + userID;

                response.sendRedirect(redirect);
            }catch (Exception e) {
                log.error("Error during OAuth2 success handling for email: {}", email, e);
                response.sendRedirect(frontendUrl + "/login?error=oauth_failed");
            }

        }

    }
}
