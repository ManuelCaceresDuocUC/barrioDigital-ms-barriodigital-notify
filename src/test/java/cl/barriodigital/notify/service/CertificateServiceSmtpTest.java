package cl.barriodigital.notify.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.io.ByteArrayOutputStream;
import java.util.Base64;
import java.util.Properties;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import cl.barriodigital.notify.dto.CertificateEvent;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;

class CertificateServiceSmtpTest {

    private static final byte[] PDF = "%PDF-1.7 contenido de prueba".getBytes();

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final MimeMessage message = new MimeMessage(Session.getInstance(new Properties()));

    private static CertificateEvent event(String to, String file, String content) {
        return new CertificateEvent(to, "Ana", 15L, "INGRESO", file, content);
    }

    private static String pdfBase64() {
        return Base64.getEncoder().encodeToString(PDF);
    }

    @Test
    void conEnvioDesactivadoSoloSimulaYNoCreaElCorreo() {
        CertificateService service = new CertificateService(mailSender, false, "");

        service.dispatch(event("ana@correo.cl", "comprobante-ingreso-15.pdf", pdfBase64()));

        verifyNoMoreInteractions(mailSender);
    }

    @Test
    void conEnvioActivadoEnviaElCorreoConElPdfAdjunto() throws Exception {
        when(mailSender.createMimeMessage()).thenReturn(message);
        CertificateService service = new CertificateService(mailSender, true, "app@gmail.com");

        service.dispatch(event("  ana@correo.cl ", "comprobante-ingreso-15.pdf", pdfBase64()));

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        MimeMessage sent = captor.getValue();
        sent.saveChanges();
        assertThat(sent.getFrom()[0].toString()).isEqualTo("app@gmail.com");
        assertThat(sent.getAllRecipients()[0].toString()).isEqualTo("ana@correo.cl");
        assertThat(sent.getSubject()).isEqualTo("Comprobante de ingreso de tu trámite N° 15");
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        sent.writeTo(raw);
        String mime = raw.toString();
        assertThat(mime).contains("comprobante-ingreso-15.pdf").contains("application/pdf");
    }

    @Test
    void elCertificadoDeResolucionTieneSuPropioAsunto() throws Exception {
        when(mailSender.createMimeMessage()).thenReturn(message);
        CertificateService service = new CertificateService(mailSender, true, "app@gmail.com");

        service.dispatch(new CertificateEvent("ana@correo.cl", null, 15L, "RESOLUCION",
                "certificado-resolucion-15.pdf", pdfBase64()));

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());
        assertThat(captor.getValue().getSubject()).isEqualTo("Certificado de resolución de tu trámite N° 15");
    }

    @Test
    void sinDestinatarioArchivoOContenidoSeRechazaSinEnviar() {
        CertificateService service = new CertificateService(mailSender, true, "app@gmail.com");

        assertThatThrownBy(() -> service.dispatch(event(null, "a.pdf", pdfBase64())))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.dispatch(event("ana@correo.cl", " ", pdfBase64())))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.dispatch(event("ana@correo.cl", "a.pdf", null)))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoMoreInteractions(mailSender);
    }

    @Test
    void unContenidoQueNoEsBase64SeRechaza() {
        CertificateService service = new CertificateService(mailSender, true, "app@gmail.com");

        assertThatThrownBy(() -> service.dispatch(event("ana@correo.cl", "a.pdf", "%%%no-es-base64%%%")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("base64");
        verifyNoMoreInteractions(mailSender);
    }

    @Test
    void unFalloDelServidorSePropagaParaQueElConsumidorReintente() {
        when(mailSender.createMimeMessage()).thenReturn(message);
        doThrow(new MailSendException("SMTP caído")).when(mailSender).send(any(MimeMessage.class));
        CertificateService service = new CertificateService(mailSender, true, "app@gmail.com");

        assertThatThrownBy(() -> service.dispatch(event("ana@correo.cl", "a.pdf", pdfBase64())))
                .isInstanceOf(MailSendException.class);
    }

    @Test
    void activarElEnvioSinRemitenteFallaAlArrancar() {
        assertThatThrownBy(() -> new CertificateService(mailSender, true, " "))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("MAIL_USERNAME");
    }

    @Test
    void elToStringNoVuelcaElPdf() {
        assertThat(event("ana@correo.cl", "a.pdf", pdfBase64()).toString())
                .doesNotContain(pdfBase64()).contains("requestId=15");
    }
}
