package cl.barriodigital.notify.service;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import cl.barriodigital.notify.dto.CrewTicketEvent;
import lombok.extern.slf4j.Slf4j;

/**
 * Envía a la cuadrilla la orden de visita («ticket») de una solicitud que pasó a EN_TERRENO.
 *
 * <p>El número del ticket es el de la solicitud. Con {@code barriodigital.mail.enabled=false} (por defecto)
 * solo registra que lo simula. Un fallo de envío se propaga para que el consumidor reintente o mande el
 * mensaje a la DLQ. El correo no lleva datos personales del vecino: solo lo que la cuadrilla necesita.
 */
@Slf4j
@Service
public class CrewTicketService {

    private final JavaMailSender mailSender;
    private final boolean enabled;
    private final String from;

    public CrewTicketService(JavaMailSender mailSender,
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

    public void assign(CrewTicketEvent event) {
        if (isBlank(event.ticketId())) {
            throw new IllegalArgumentException("El ticket debe tener un identificador");
        }
        if (isBlank(event.crewEmail())) {
            throw new IllegalArgumentException("El ticket " + event.ticketId() + " no tiene correo de cuadrilla");
        }
        String to = event.crewEmail().trim();
        log.info("Ticket de visita {} (trámite '{}', prioridad {}) para la cuadrilla {}",
                event.ticketId(), event.category(), event.priority(), event.crewName());

        if (!enabled) {
            log.info("[SIMULADO] Orden de visita {} para {}: no se envía (MAIL_ENABLED=false)",
                    event.ticketId(), EmailService.maskEmail(to));
            return;
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject(event));
        message.setText(body(event));
        mailSender.send(message);
        log.info("Orden de visita {} enviada a {}", event.ticketId(), EmailService.maskEmail(to));
    }

    static String subject(CrewTicketEvent event) {
        String category = isBlank(event.category()) ? "" : " - " + event.category().trim();
        return "Orden de visita N° " + event.ticketId().trim() + category;
    }

    static String body(CrewTicketEvent event) {
        StringBuilder sb = new StringBuilder();
        sb.append(isBlank(event.crewName()) ? "Hola" : "Hola cuadrilla " + event.crewName().trim())
                .append(",\n\nse asignó una visita en terreno.\n\n");
        line(sb, "Ticket N°", event.ticketId());
        line(sb, "Trámite", event.category());
        line(sb, "Dirección", event.location());
        line(sb, "Prioridad", priority(event.priority()));

        sb.append("\nCuadrilla\n");
        line(sb, "Integrantes", event.crewMembers());
        line(sb, "Vehículo", vehicle(event));
        line(sb, "Teléfono de contacto", event.contactPhone());

        List<CrewTicketEvent.Detail> details = event.details() == null ? List.of() : event.details();
        if (!details.isEmpty()) {
            sb.append("\nDatos de la solicitud\n");
            details.forEach(d -> line(sb, d.label(), d.value()));
        }
        return sb.append("\nBarrioDigital").toString();
    }

    private static String vehicle(CrewTicketEvent event) {
        if (isBlank(event.vehiclePlate())) {
            return null;
        }
        return isBlank(event.vehicleType())
                ? event.vehiclePlate().trim()
                : event.vehiclePlate().trim() + " (" + event.vehicleType().trim() + ")";
    }

    private static String priority(String priority) {
        if (isBlank(priority)) {
            return null;
        }
        return switch (priority.trim().toUpperCase()) {
            case "ALTA" -> "Alta";
            case "BAJA" -> "Baja";
            default -> "Normal";
        };
    }

    private static void line(StringBuilder sb, String label, String value) {
        if (!isBlank(label) && !isBlank(value)) {
            sb.append(label.trim()).append(": ").append(value.trim()).append('\n');
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
