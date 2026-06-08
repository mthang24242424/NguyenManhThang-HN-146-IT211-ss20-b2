package com.example.bai2.controller;

import com.example.bai2.dto.AuthResponse;
import com.example.bai2.dto.LoginRequest;
import com.example.bai2.dto.MessageResponse;
import com.example.bai2.dto.RefreshRequest;
import com.example.bai2.model.Account;
import com.example.bai2.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/gallery/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request);
    }

    @PostMapping("/logout")
    public MessageResponse logout(@AuthenticationPrincipal Account account) {
        authService.logout(account);
        return new MessageResponse("Logged out successfully");
    }
}
