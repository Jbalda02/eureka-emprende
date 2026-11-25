package com.example.eureka.shared.mail.adapter;

import com.example.eureka.shared.mail.CorreoException;
import com.example.eureka.shared.mail.port.CorreoPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * Envía los correos por SMTP con el servidor configurado en {@code spring.mail.*} (variables MAIL_*).
 */
@Component
public class SmtpCorreoAdapter implements CorreoPort {

    private final JavaMailSender mailSender;
    private final String remitente;

    public SmtpCorreoAdapter(JavaMailSender mailSender,
                             @Value("${app.mail.from:no-reply@conectaemprende.local}") String remitente) {
        this.mailSender = mailSender;
        this.remitente = remitente;
    }

    @Override
    public void enviar(String destinatario, String asunto, String cuerpo) {
        SimpleMailMessage mensaje = new SimpleMailMessage();
        mensaje.setFrom(remitente);
        mensaje.setTo(destinatario);
        mensaje.setSubject(asunto);
        mensaje.setText(cuerpo);
        try {
            mailSender.send(mensaje);
        } catch (MailException e) {
            throw new CorreoException("El servidor de correo no aceptó el mensaje", e);
        }
    }
}
