package com.authservice.auth;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
class AuthController {
	private final LoginService loginService;

	@PostMapping("/login")
	LoginResponse login(@Valid @RequestBody final LoginRequest request) {
		return LoginResponse.from(loginService.login(request.email(), request.password()));
	}
}
