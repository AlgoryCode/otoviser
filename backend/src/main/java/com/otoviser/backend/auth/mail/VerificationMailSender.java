package com.otoviser.backend.auth.mail;

/** Sends the 6-digit codes for e-mail verification and password change. */
public interface VerificationMailSender {

    enum Kind { EMAIL_VERIFICATION, PASSWORD_CHANGE }

    void send(Kind kind, String email, String userName, String code, int validityMinutes);
}
