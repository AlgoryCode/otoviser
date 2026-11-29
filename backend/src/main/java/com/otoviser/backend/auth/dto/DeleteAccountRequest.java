package com.otoviser.backend.auth.dto;

import jakarta.validation.constraints.NotBlank;

/** The account's password, asked again before it is deleted. */
public record DeleteAccountRequest(@NotBlank(message = "{validation.password.required}") String password) {
}
