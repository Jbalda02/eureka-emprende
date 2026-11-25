package com.example.eureka.shared.mail.adapter;

import com.example.eureka.shared.mail.CorreoException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class SmtpCorreoAdapterTest {

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final SmtpCorreoAdapter adapter = new SmtpCorreoAdapter(mailSender, "no-reply@conectaemprende.local");

    @Test
    void enviaElCorreoDesdeElRemitenteConfigurado() {
        adapter.enviar("ana@uees.edu.ec", "Asunto", "Cuerpo");

        ArgumentCaptor<SimpleMailMessage> mensaje = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(mensaje.capture());
        assertThat(mensaje.getValue().getFrom()).isEqualTo("no-reply@conectaemprende.local");
        assertThat(mensaje.getValue().getTo()).containsExactly("ana@uees.edu.ec");
        assertThat(mensaje.getValue().getSubject()).isEqualTo("Asunto");
        assertThat(mensaje.getValue().getText()).isEqualTo("Cuerpo");
    }

    @Test
    void traduceLosErroresDelServidorDeCorreo() {
        doThrow(new MailSendException("Connection refused")).when(mailSender).send(any(SimpleMailMessage.class));

        assertThatThrownBy(() -> adapter.enviar("ana@uees.edu.ec", "Asunto", "Cuerpo"))
                .isInstanceOf(CorreoException.class)
                .hasCauseInstanceOf(MailSendException.class);
    }
}
