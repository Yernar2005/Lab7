package com.jwt.lab7.controller;


import com.jwt.lab7.dto.AuthResponse;
import com.jwt.lab7.dto.LoginRequest;
import com.jwt.lab7.dto.RefreshRequest;
import com.jwt.lab7.dto.RegisterRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import com.jwt.lab7.service.AuthService;

@RequestMapping("api/auth")
@RestController
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@RequestBody RegisterRequest registerRequest) {
        return ResponseEntity.ok(authService.register(registerRequest));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@RequestBody LoginRequest loginRequest) {
        return ResponseEntity.ok(authService.login(loginRequest));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(@RequestBody RefreshRequest refreshRequest) {
        return ResponseEntity.ok(authService.refresh(refreshRequest.getRefreshToken()));
    }

    @GetMapping("/access")
    public  ResponseEntity<String> access (Authentication authentication){
        String userEmail = authentication.getName();
        return ResponseEntity.ok("You have access");
    }

}
