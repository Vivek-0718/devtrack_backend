package com.devtrack.config;

import com.devtrack.dto.AuthRequestDto;
import com.devtrack.dto.AuthResponseDto;
import com.devtrack.entity.User;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

@Service
public class AuthService {
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(AuthenticationManager authenticationManager, JwtService jwtService) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    public AuthResponseDto login(AuthRequestDto request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword()));

        UserDetails userDetails = (UserDetails) authentication.getPrincipal();
        return createAccessToken(userDetails);
    }

    public AuthResponseDto issueAccessToken(User user) {
        UserDetails userDetails = org.springframework.security.core.userdetails.User
                .withUsername(user.getEmail())
                .password(user.getPassword())
                .authorities("ROLE_" + user.getRole().name())
                .build();
        return createAccessToken(userDetails);
    }

    private AuthResponseDto createAccessToken(UserDetails userDetails) {
        String token = jwtService.generateToken(userDetails);
        return new AuthResponseDto(token, "Bearer", jwtService.getExpirationSeconds());
    }
}
