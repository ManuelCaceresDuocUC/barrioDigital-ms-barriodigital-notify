package cl.barriodigital.notify.service;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.mock;
import org.springframework.mail.javamail.JavaMailSender;
import cl.barriodigital.notify.dto.CertificateEvent;
import cl.barriodigital.notify.dto.CrewTicketEvent;
import cl.barriodigital.notify.dto.EmailNotificationEvent;

class NotificationServicesTest {

    private final EmailService emailService = new EmailService(mock(JavaMailSender.class), false, "");
    private final CrewTicketService crewTicketService = new CrewTicketService(mock(JavaMailSender.class), false, "");
    private final CertificateService certificateService = new CertificateService(mock(JavaMailSender.class), false, "");

    @Test
    void correoValidoSeProcesaSinError() {
        var event = new EmailNotificationEvent("a@b.cl", "Asunto", "Cuerpo", "P-1");
        assertThatCode(() -> emailService.send(event)).doesNotThrowAnyException();
    }

    @Test
    void correoSinDestinatarioLanzaExcepcion() {
        var event = new EmailNotificationEvent(" ", "Asunto", "Cuerpo", "P-1");
        assertThatThrownBy(() -> emailService.send(event)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void ticketSinIdentificadorLanzaExcepcion() {
        var event = new CrewTicketEvent(null, "ALUMBRADO", "Plaza", "ALTA", null, null, "c@municipio.cl", null, null, null, java.util.List.of());
        assertThatThrownBy(() -> crewTicketService.assign(event)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void certificadoSinDestinatarioLanzaExcepcion() {
        var event = new CertificateEvent("", "Ana", 15L, "INGRESO", "comprobante-ingreso-15.pdf", "AQID");
        assertThatThrownBy(() -> certificateService.dispatch(event)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void ticketYCertificadoValidosSeProcesanSinError() {
        assertThatCode(() -> crewTicketService.assign(new CrewTicketEvent("T-1", "ALUMBRADO", "Plaza", "ALTA", "Cuadrilla Norte", "Juan", "cuadrilla@municipio.cl", "ABCD12", null, null, java.util.List.of())))
                .doesNotThrowAnyException();
        assertThatCode(() -> certificateService.dispatch(
                new CertificateEvent("ana@correo.cl", "Ana", 15L, "INGRESO", "comprobante-ingreso-15.pdf", "AQID")))
                .doesNotThrowAnyException();
    }
}