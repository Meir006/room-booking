package kz.sdu.roombooking.notification;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import lombok.extern.slf4j.Slf4j;

// sends a plain text email to a student; the address is "<student id>@<domain>"
@Slf4j
@Service
public class EmailSender {

    private final JavaMailSender mailSender;   // null when no mail server is configured
    private final String domain;
    private final String from;

    @Autowired
    public EmailSender(ObjectProvider<JavaMailSender> mailSender,
                       @Value("${app.mail.domain}") String domain,
                       @Value("${app.mail.from}") String from) {
        this(mailSender.getIfAvailable(), domain, from);
    }

    EmailSender(JavaMailSender mailSender, String domain, String from) {
        this.mailSender = mailSender;
        this.domain = domain;
        this.from = from;
        if (mailSender == null) {
            log.info("No mail server configured (spring.mail.host), email notifications are disabled");
        }
    }

    public String addressOf(Long studentId) {
        return studentId + "@" + domain;
    }

    // never throws: a mail problem must not break a booking
    public void send(Long studentId, String subject, String text) {
        if (mailSender == null) {
            return;
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(addressOf(studentId));
        message.setSubject(subject);
        message.setText(text);

        try {
            mailSender.send(message);
            log.info("Email \"{}\" sent to student {}", subject, studentId);
        } catch (MailException e) {
            log.warn("Could not send email to student {}: {}", studentId, e.getMessage());
        }
    }
}
