package com.cinema.auth.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    @Autowired
    private JavaMailSender mailSender;

    public void sendPasswordResetEmail(String to, String username, String token) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(to);
        message.setSubject("Cinema System - Recuperación de contraseña");
        message.setText(
                "Hola " + username + ",\n\n" +
                "Recibimos una solicitud para restablecer tu contraseña.\n\n" +
                "Tu código de recuperación es: " + token + "\n\n" +
                "Este código es válido por 15 minutos. Si no solicitaste " +
                "este cambio, puedes ignorar este correo.\n\n" +
                "— Cinema System"
        );
        mailSender.send(message);
    }
}
