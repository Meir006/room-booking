package kz.sdu.roombooking.notification;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

class EmailSenderTest {

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final EmailSender sender = new EmailSender(mailSender, "unimail.com", "no-reply@unimail.com");

    @Test
    void addressIsTheStudentIdAtTheConfiguredDomain() {
        assertEquals("240107010@unimail.com", sender.addressOf(240107010L));
    }

    @Test
    void sendsTheMessageToTheStudentsAddress() {
        sender.send(240107010L, "Hello", "Some text");

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage sent = captor.getValue();

        assertArrayEquals(new String[] {"240107010@unimail.com"}, sent.getTo());
        assertEquals("no-reply@unimail.com", sent.getFrom());
        assertEquals("Hello", sent.getSubject());
        assertEquals("Some text", sent.getText());
    }

    @Test
    void doesNothingWithoutAMailServer() {
        EmailSender disabled = new EmailSender((JavaMailSender) null, "unimail.com", "no-reply@unimail.com");

        assertDoesNotThrow(() -> disabled.send(240107010L, "Hello", "Some text"));
    }

    @Test
    void aFailingMailServerDoesNotThrow() {
        doThrow(new MailSendException("server down")).when(mailSender).send(any(SimpleMailMessage.class));

        assertDoesNotThrow(() -> sender.send(240107010L, "Hello", "Some text"));
    }
}
