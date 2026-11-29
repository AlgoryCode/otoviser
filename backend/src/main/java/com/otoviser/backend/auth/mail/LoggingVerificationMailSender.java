package com.otoviser.backend.auth.mail;

import lombok.extern.slf4j.Slf4j;

/** Development stand-in for SMTP: the code goes to the log instead of an inbox. */
@Slf4j
public class LoggingVerificationMailSender implements VerificationMailSender {

    @Override
    public void send(Kind kind, String email, String userName, String code, int validityMinutes) {
        log.warn("[mail:{}] to={} code={} (valid {} min) — SMTP not configured", kind, email, code, validityMinutes);
    }
}
