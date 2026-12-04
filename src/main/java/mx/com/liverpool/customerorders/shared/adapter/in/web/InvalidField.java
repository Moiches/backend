package mx.com.liverpool.customerorders.shared.adapter.in.web;

/**
 * Dato de entrada que no pasó la validación, tal como aparece en {@code invalidFields}.
 *
 * @param field nombre del campo o del parámetro, como lo envió el cliente
 * @param message por qué no es válido, en español
 */
public record InvalidField(String field, String message) {}
