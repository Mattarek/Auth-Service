package com.authservice.account;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/accounts")
@RequiredArgsConstructor
class AccountController {
	private final RegistrationService registrationService;
	private final ActivationService activationService;
	private final PasswordChangeService passwordChangeService;

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	AccountResponse register(@Valid @RequestBody final RegisterAccountRequest request) {
		return AccountResponse.from(registrationService.register(request.email(), request.password()));
	}

	@PutMapping("/me/password")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void changePassword(
			@AuthenticationPrincipal final Jwt jwt,
			@Valid @RequestBody final ChangePasswordRequest request
	) {
		passwordChangeService.changePassword(
				UUID.fromString(jwt.getSubject()),
				request.currentPassword(),
				request.newPassword()
		);
	}

	@PostMapping("/activation")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	void activate(@Valid @RequestBody final ActivateAccountRequest request) {
		activationService.activate(request.token());
	}

	@PostMapping("/activation/resend")
	@ResponseStatus(HttpStatus.ACCEPTED)
	void resendActivationLink(@Valid @RequestBody final ResendActivationRequest request) {
		activationService.resendActivationLink(request.email());
	}
}
