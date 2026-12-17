package com.example.real_time_messaging_system.controller;


import com.example.real_time_messaging_system.dto.request.LoginRequest;
import com.example.real_time_messaging_system.dto.request.RefreshRequest;
import com.example.real_time_messaging_system.dto.response.LoginResponse;
import com.example.real_time_messaging_system.dto.request.RegisterRequest;
import com.example.real_time_messaging_system.entity.User;
import com.example.real_time_messaging_system.repository.UserRepository;
import com.example.real_time_messaging_system.security.CustomUserDetailsService;
import com.example.real_time_messaging_system.security.JwtUtility;
import com.example.real_time_messaging_system.service.UserService;
import io.jsonwebtoken.ExpiredJwtException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController()
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;
    private final CustomUserDetailsService userDetailsService;
    private final JwtUtility jwtUtility;
    private final UserRepository userRepository;
    private final AuthenticationManager authenticationManager;


    @PostMapping("/create")
    public ResponseEntity<?> registerUser(@RequestBody RegisterRequest request){
        log.info("Received request to register user {}", request);
        return ResponseEntity.ok(userService.createUser(request));
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@RequestBody LoginRequest loginRequest){
          authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(loginRequest.email(), loginRequest.password()));
          var user = userDetailsService.loadUserByUsername(loginRequest.email());
          var userId = userRepository.findByEmail(loginRequest.email()).get().getUserId();

            var accessToken = jwtUtility.createAccessToken(user);
            var refreshToken = jwtUtility.createRefreshToken(user);
            return ResponseEntity.ok(new LoginResponse(accessToken, refreshToken,userId));

    }

    @PostMapping("/refresh")
    public ResponseEntity<LoginResponse> refresh(@RequestBody RefreshRequest refreshRequest) {
           String token = refreshRequest.token();
           try {

               String tokenType = jwtUtility.getClaimFromToken(token).get("type").toString();

               if(!tokenType.equals("refresh")) {
                   return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
               }

               String email = jwtUtility.getUsernameFromToken(token);

               if(jwtUtility.isTokenExpired(token)) {
                   return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(null);
               }

               UserDetails userDetails = userDetailsService.loadUserByUsername(email);
               User user = userRepository.findByEmail(email).orElseThrow(() -> new UsernameNotFoundException("User not found"));
               var userId = user.getUserId();
               String accessToken = jwtUtility.createAccessToken(userDetails);
               String refreshToken = jwtUtility.createRefreshToken(userDetails);

               log.info("Tokens refreshed for {}", email);

               return ResponseEntity.ok(new LoginResponse(accessToken, refreshToken,userId));

           }catch (ExpiredJwtException e) {
               return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(null);
           }catch (Exception e) {
               return ResponseEntity.status(HttpStatus.FORBIDDEN).body(null);
           }

    }
}
