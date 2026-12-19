package com.chloros.usermanagement.service;

import jakarta.mail.internet.MimeMessage;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final String mailHost;
    private final String from;

    public MailService(
            ObjectProvider<JavaMailSender> mailSender,
            @Value("${spring.mail.host:}") String mailHost,
            @Value("${chloros.mail-from}") String from) {
        this.mailSender = mailSender;
        this.mailHost = mailHost;
        this.from = from;
    }

    public boolean isConfigured() {
        return mailHost != null && !mailHost.isBlank() && mailSender.getIfAvailable() != null;
    }

    public void send(String to, String subject, String body) {
        send(to, subject, body, List.of());
    }

    public void send(String to, String subject, String body, List<Attachment> attachments) {
        if (!isConfigured()) {
            log.info("Mail not configured. Would send to {} subject={} body={}", to, subject, body);
            return;
        }
        try {
            JavaMailSender sender = mailSender.getObject();
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true);
            helper.setFrom(from);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(body);
            for (Attachment attachment : attachments) {
                helper.addAttachment(attachment.filename(), new ByteArrayResource(attachment.data()), attachment.contentType());
            }
            sender.send(message);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to send email: " + ex.getMessage(), ex);
        }
    }

    public record Attachment(String filename, String contentType, byte[] data) {}

    public static List<Attachment> attachments(Attachment... items) {
        List<Attachment> list = new ArrayList<>();
        for (Attachment item : items) {
            list.add(item);
        }
        return list;
    }
}
