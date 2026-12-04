package mx.com.liverpool.customerorders.customer.application.port.in;

import mx.com.liverpool.customerorders.customer.domain.Email;

/**
 * Datos de un cliente que se pueden cambiar: el nombre, los apellidos y el correo.
 *
 * <p>Solo los transporta; las reglas las revisa el {@link
 * mx.com.liverpool.customerorders.customer.domain.Customer}.
 *
 * @param firstName nombre o nombres
 * @param paternalLastName apellido paterno
 * @param maternalLastName apellido materno, o {@code null} si no tiene
 * @param email correo electrónico
 */
public record CustomerData(
    String firstName, String paternalLastName, String maternalLastName, Email email) {}
