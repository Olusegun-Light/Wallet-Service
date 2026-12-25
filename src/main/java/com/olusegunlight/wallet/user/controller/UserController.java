package com.olusegunlight.wallet.user.controller;

import com.olusegunlight.wallet.common.security.Requester;
import com.olusegunlight.wallet.user.dto.RegisterRequest;
import com.olusegunlight.wallet.user.dto.UpdateProfileRequest;
import com.olusegunlight.wallet.user.dto.UserResponse;
import com.olusegunlight.wallet.user.service.RegistrationService;
import com.olusegunlight.wallet.user.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;
    private final RegistrationService registrationService;

    public UserController(UserService userService, RegistrationService registrationService) {
        this.userService = userService;
        this.registrationService = registrationService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return UserResponse.from(registrationService.register(request));
    }

    @GetMapping("/{id}")
    public UserResponse get(@PathVariable UUID id, Authentication authentication) {
        return UserResponse.from(userService.findVisibleTo(id, Requester.from(authentication)));
    }

    @PatchMapping("/{id}")
    public UserResponse updateProfile(@PathVariable UUID id, @Valid @RequestBody UpdateProfileRequest request,
                                      Authentication authentication) {

        return UserResponse.from(userService.updateOwnProfile(id, authentication.getName(), request));
    }
}
