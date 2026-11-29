package com.otoviser.backend.auth.mail;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.web.util.HtmlUtils;

import java.nio.charset.StandardCharsets;

@Slf4j
@RequiredArgsConstructor
public class SmtpVerificationMailSender implements VerificationMailSender {

    private final JavaMailSender mailSender;
    private final String from;

    @Override
    public void send(Kind kind, String email, String userName, String code, int validityMinutes) {
        String subject = kind == Kind.EMAIL_VERIFICATION ? "OtoViser e-posta doğrulama kodunuz" : "OtoViser şifre değiştirme kodunuz";
        String intro = kind == Kind.EMAIL_VERIFICATION
                ? "OtoViser hesabınızı doğrulamak için aşağıdaki kodu uygulamaya girin."
                : "Şifrenizi değiştirmek için aşağıdaki kodu uygulamaya girin. Bu işlemi siz başlatmadıysanız bu e-postayı yok sayın.";
        String html = """
                <div style="font-family:Arial,sans-serif;max-width:480px;margin:auto;color:#1E1033">
                  <h2 style="color:#6417F9;margin-bottom:4px">OtoViser</h2>
                  <p>Merhaba %s,</p>
                  <p>%s</p>
                  <p style="font-size:32px;font-weight:bold;letter-spacing:8px;background:#F3EEFF;padding:16px;text-align:center;border-radius:12px">%s</p>
                  <p style="color:#6B6480">Kod %d dakika geçerlidir.</p>
                </div>
                """.formatted(HtmlUtils.htmlEscape(userName), intro, code, validityMinutes);
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, StandardCharsets.UTF_8.name());
            helper.setFrom(from);
            helper.setTo(email);
            helper.setSubject(subject);
            helper.setText(html, true);
            mailSender.send(message);
        } catch (MessagingException | MailException ex) {
            log.error("Verification mail could not be sent kind={} to={}: {}", kind, email, ex.getMessage());
            throw new IllegalStateException("Doğrulama kodu gönderilemedi", ex);
        }
    }
}
