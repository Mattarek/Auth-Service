package com.authservice.passwordexpiry;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/password-expiry")
@RequiredArgsConstructor
public class PasswordExpiryController {
	private final PasswordExpiryService passwordExpiryService;

	@PostMapping("/confirmation")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void confirmPasswordChange(@Valid @RequestBody final PasswordExpiryConfirmationRequest passwordExpiryConfirmationRequest) {
		passwordExpiryService.confirmPasswordChange(
				passwordExpiryConfirmationRequest.token(),
				passwordExpiryConfirmationRequest.newPassword()
		);
	}
}
