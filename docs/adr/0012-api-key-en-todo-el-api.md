# Todo el API exige API key, lecturas incluidas

El examen no pide autenticación, pero las lecturas de clientes exponen nombre y correo, datos personales que protege la LFPDPPP. Por eso todo `/api/v1/**` exige una API key en el encabezado `X-API-Key`, y solo quedan abiertos Swagger UI, el contrato y `/actuator/health`. Es lo más simple que quien evalúa puede usar desde el botón *Authorize* de Swagger UI. En producción lo reemplaza OAuth2 Resource Server con JWT del proveedor de identidad corporativo, sin tocar el núcleo.

## Opciones consideradas

- Sin autenticación, como permite el examen: deja expuestos los datos personales de todos los clientes.
- OAuth2 desde el examen: obligaría a quien evalúa a levantar un proveedor de identidad solo para probar.

## Consecuencias

- La clave nunca entra al repo: la local sale de `.env` y la de la nube va en el mensaje de entrega.
- El rate limiting no vive en la app; en producción lo aplica el API gateway.
