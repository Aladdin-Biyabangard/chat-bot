package az.ingress.aichatbot.service.otp;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.MailParseException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;

@Service
@Slf4j
@RequiredArgsConstructor
public class CustomEmailService {

    private final TemplateEngine templateEngine;
    private final JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String mailUsername;

    /** Optional override; must be a valid mailbox address (same as auth user for most providers). */
    @Value("${spring.mail.from:}")
    private String mailFromOverride;

    /**
     * Sends synchronously so SMTP failures roll back the surrounding transaction and the API can return an error.
     * (Async send previously logged success even when later steps failed, and hid errors from the client.)
     */
    public void send(EmailDto emailDto) {
        try {
            var message = mailSender.createMimeMessage();
            buildMessageHelper(emailDto, mailSender, message);
            mailSender.send(message);
        } catch (IOException | MessagingException e) {
            log.error("Failed to build email for {}", emailDto.getTo(), e);
            throw new MailParseException("Failed to build email", e);
        } catch (MailException e) {
            log.error("SMTP rejected or failed sending to {}", emailDto.getTo(), e);
            throw e;
        }
        log.info("SMTP accepted message to {} (subject: {})", emailDto.getTo(), emailDto.getSubject());
    }

    public void buildMessageHelper(EmailDto emailDto,
                                   JavaMailSender mailSender, MimeMessage message) throws IOException, MessagingException {
        var helper = new MimeMessageHelper(message, true, "UTF-8");

        String from = resolveFromAddress(emailDto);
        if (from == null || from.isBlank()) {
            throw new MessagingException(
                    "Mail \"from\" address is missing. Set spring.mail.username (full email) or spring.mail.from.");
        }
        helper.setFrom(new InternetAddress(from.trim()));

        helper.setTo(emailDto.getTo());
        helper.setSubject(emailDto.getSubject());

        Context context = new Context();
        for (String key : emailDto.getVariables().keySet()) {
            context.setVariable(key, emailDto.getVariables().get(key));
        }
//        if (emailDto.getFileUrls() != null && !emailDto.getFileUrls().isEmpty()) {
//            List<String> fileUrls = emailDto.getFileUrls();
//            for (String fileUrl : fileUrls) {
//                byte[] fileBytes = downloadFileAsBytes(fileUrl);
//                String fileName = fileUrl.substring(fileUrl.lastIndexOf("/") + 1);
//
//                if (fileName.contains("?")) {
//                    fileName = fileName.substring(0, fileName.indexOf("?"));
//                }
//
//                helper.addAttachment(fileName, new ByteArrayResource(fileBytes));
//            }
//        }
        String htmlContent = templateEngine.process(emailDto.getTemplate().name().toLowerCase(), context);
        helper.setText(htmlContent, true);
    }

    private String resolveFromAddress(EmailDto emailDto) {
        if (emailDto.getFrom() != null && !emailDto.getFrom().isBlank()) {
            return emailDto.getFrom().trim();
        }
        if (mailFromOverride != null && !mailFromOverride.isBlank()) {
            return mailFromOverride.trim();
        }
        return mailUsername != null ? mailUsername.trim() : "";
    }

    public byte[] downloadFileAsBytes(String fileUrl) throws IOException {
        try {
            URI uri = URI.create(fileUrl);
            URL url = uri.toURL();

            try (InputStream in = url.openStream()) {
                return in.readAllBytes();
            }
        } catch (IllegalArgumentException e) {
            throw new IOException("Invalid URL: " + fileUrl, e);
        }
    }

}