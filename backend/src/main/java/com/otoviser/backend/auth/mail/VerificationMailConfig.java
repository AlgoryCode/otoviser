package com.otoviser.backend.auth.mail;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.util.StringUtils;

/**
 * SMTP when {@code spring.mail.host} is configured; otherwise the codes are only written to the log, so local and
 * stage runs work without a mail server (read the code from the backend log).
 */
@Slf4j
@Configuration
public class VerificationMailConfig {

    @Bean
    VerificationMailSender verificationMailSender(
            ObjectProvider<JavaMailSender> javaMailSender,
            @Value("${spring.mail.host:}") String host,
            @Value("${app.mail.from:OtoViser <no-reply@otoviser.com>}") String from
    ) {
        JavaMailSender sender = javaMailSender.getIfAvailable();
        if (!StringUtils.hasText(host) || sender == null) {
            log.warn("SMTP is not configured (spring.mail.host); verification codes are written to the log only");
            return new LoggingVerificationMailSender();
        }
        return new SmtpVerificationMailSender(sender, from);
    }
}
