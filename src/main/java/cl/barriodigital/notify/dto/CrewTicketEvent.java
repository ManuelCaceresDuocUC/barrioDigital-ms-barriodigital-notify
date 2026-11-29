package cl.barriodigital.notify.dto;

import java.io.Serializable;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Orden de visita para la cuadrilla (la publica ms-requests al pasar una solicitud a EN_TERRENO).
 *
 * @param ticketId  número de la solicitud
 * @param category  nombre del trámite
 * @param location  dirección de la visita; puede venir vacía
 * @param details   respuestas del formulario del vecino
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CrewTicketEvent(
    String ticketId,
    String category,
    String location,
    String priority,
    String crewName,
    String crewMembers,
    String crewEmail,
    String vehiclePlate,
    String vehicleType,
    String contactPhone,
    List<Detail> details
) implements Serializable {

    /** Una respuesta del formulario: título y valor. */
    public record Detail(String label, String value) implements Serializable {}
}
