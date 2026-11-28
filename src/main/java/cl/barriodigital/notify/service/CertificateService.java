package cl.barriodigital.notify.service;

import java.util.Base64;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import cl.barriodigital.notify.dto.CertificateEvent;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;

/**
 * Envía al vecino, como correo con adjunto, el comprobante de ingreso o el certificado de resolución.
 *
 * <p>El PDF llega ya generado desde requests (único generador); aquí solo se valida y se adjunta. Con
 * {@code barriodigital.mail.enabled=false} (por defecto) solo registra que lo simula. Un fallo de envío se
 * propaga para que el consumidor reintente o mande el mensaje a la DLQ.
 */
@Slf4j
@Service
public class CertificateService {

    private static final String PDF = "application/pdf";

    private final JavaMailSender mailSender;
    private final boolean enabled;
    private final String from;

    public CertificateService(JavaMailSender mailSender,
                              @Value("${barriodigital.mail.enabled:false}") boolean enabled,
                              @Value("${barriodigital.mail.from:}") String from) {
        if (enabled && (from == null || from.isBlank())) {
            throw new IllegalStateException(
                    "El envío de correos está activado (MAIL_ENABLED=true) pero falta MAIL_USERNAME o MAIL_FROM");
        }
        this.mailSender = mailSender;
        this.enabled = enabled;
        this.from = from;
    }

    public void dispatch(CertificateEvent event) {
        if (isBlank(event.to())) {
            throw new IllegalArgumentException("El destinatario del documento es obligatorio");
        }
        if (isBlank(event.fileName()) || isBlank(event.contentBase64())) {
            throw new IllegalArgumentException("El documento PDF es obligatorio");
        }
        byte[] pdf = decode(event.contentBase64());
        String to = event.to().trim();

        if (!enabled) {
            log.info("[SIMULADO] Documento {} ({} bytes) para {} (trámite {}): no se envía (MAIL_ENABLED=false)",
                    event.documentType(), pdf.length, EmailService.maskEmail(to), event.requestId());
            return;
        }

        MimeMessage message = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(from);
            helper.setTo(to);
            helper.setSubject(subject(event));
            helper.setText(body(event));
            helper.addAttachment(event.fileName().trim(), new ByteArrayResource(pdf), PDF);
        } catch (MessagingException ex) {
            throw new MailPreparationException("No se pudo armar el correo con el documento", ex);
        }
        mailSender.send(message);
        log.info("Documento {} enviado a {} (trámite {}, adjunto {})", event.documentType(),
                EmailService.maskEmail(to), event.requestId(), event.fileName());
    }

    private static byte[] decode(String base64) {
        try {
            return Base64.getDecoder().decode(base64.trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("El contenido del documento no es base64 válido", ex);
        }
    }

    private static String subject(CertificateEvent event) {
        String title = "RESOLUCION".equalsIgnoreCase(event.documentType())
                ? "Certificado de resolución" : "Comprobante de ingreso";
        return title + " de tu trámite N° " + event.requestId();
    }

    private static String body(CertificateEvent event) {
        String greeting = isBlank(event.requesterName()) ? "Hola" : "Hola " + event.requesterName().trim();
        String what = "RESOLUCION".equalsIgnoreCase(event.documentType())
                ? "el certificado de resolución de tu trámite N° " + event.requestId()
                : "el comprobante de ingreso de tu trámite N° " + event.requestId();
        return greeting + ",\n\nadjuntamos " + what + " en formato PDF.\n\nBarrioDigital";
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
