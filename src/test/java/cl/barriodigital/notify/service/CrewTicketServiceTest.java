package cl.barriodigital.notify.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import cl.barriodigital.notify.dto.CrewTicketEvent;

class CrewTicketServiceTest {

    private final JavaMailSender mailSender = mock(JavaMailSender.class);

    private static CrewTicketEvent event(String crewEmail) {
        return new CrewTicketEvent("15", "Reparación de luminaria pública", "Calle Larga 123", "NORMAL",
                "Cuadrilla Norte", "J. Pérez, M. Soto", crewEmail, "ABCD12", "Camioneta", "+56911112222",
                List.of(new CrewTicketEvent.Detail("Problema", "No enciende"),
                        new CrewTicketEvent.Detail("Número del poste", " ")));
    }

    @Test
    void conEnvioDesactivadoSoloSimula() {
        new CrewTicketService(mailSender, false, "").assign(event("cuadrilla@municipio.cl"));

        verifyNoInteractions(mailSender);
    }

    @Test
    void conEnvioActivadoEnviaLaOrdenALaCuadrilla() {
        new CrewTicketService(mailSender, true, "app@gmail.com").assign(event(" cuadrilla@municipio.cl "));

        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        SimpleMailMessage sent = captor.getValue();
        assertThat(sent.getFrom()).isEqualTo("app@gmail.com");
        assertThat(sent.getTo()).containsExactly("cuadrilla@municipio.cl");
        assertThat(sent.getSubject()).isEqualTo("Orden de visita N° 15 - Reparación de luminaria pública");
        assertThat(sent.getText())
                .contains("Ticket N°: 15")
                .contains("Dirección: Calle Larga 123")
                .contains("Prioridad: Normal")
                .contains("Integrantes: J. Pérez, M. Soto")
                .contains("Vehículo: ABCD12 (Camioneta)")
                .contains("Problema: No enciende")
                .doesNotContain("Número del poste");
    }

    @Test
    void sinCorreoDeCuadrillaSeRechaza() {
        CrewTicketService service = new CrewTicketService(mailSender, true, "app@gmail.com");

        assertThatThrownBy(() -> service.assign(event(" "))).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(mailSender);
    }

    @Test
    void unFalloDeEnvioSePropagaParaQueElConsumidorReintente() {
        doThrow(new MailSendException("SMTP caído")).when(mailSender).send(any(SimpleMailMessage.class));
        CrewTicketService service = new CrewTicketService(mailSender, true, "app@gmail.com");

        assertThatThrownBy(() -> service.assign(event("cuadrilla@municipio.cl")))
                .isInstanceOf(MailSendException.class);
    }

    @Test
    void activarElEnvioSinRemitenteFalla() {
        assertThatThrownBy(() -> new CrewTicketService(mailSender, true, " "))
                .isInstanceOf(IllegalStateException.class);
    }
}
