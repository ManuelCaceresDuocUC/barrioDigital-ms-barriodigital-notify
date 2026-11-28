package cl.barriodigital.notify.dto;

import java.io.Serializable;

/**
 * Pedido de enviar un documento PDF al vecino. Debe coincidir con el que publica requests.
 *
 * @param to            correo del vecino
 * @param requesterName nombre del vecino (puede venir vacío)
 * @param requestId     número de la solicitud
 * @param documentType  INGRESO (comprobante) o RESOLUCION (certificado)
 * @param fileName      nombre del archivo adjunto
 * @param contentBase64 el PDF ya generado, codificado en base64
 */
public record CertificateEvent(
    String to,
    String requesterName,
    Long requestId,
    String documentType,
    String fileName,
    String contentBase64
) implements Serializable {

    /** Sin el contenido: un {@code toString} nunca debe volcar el PDF completo en un log. */
    @Override
    public String toString() {
        return "CertificateEvent[requestId=%s, documentType=%s, fileName=%s]".formatted(requestId, documentType, fileName);
    }
}
