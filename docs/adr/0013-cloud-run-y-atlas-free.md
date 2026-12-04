# La demo en la nube corre en Cloud Run con Atlas Free

La aplicación se despliega en Cloud Run con facturación por solicitud y mínimo 0 instancias, y la base es un cluster Atlas Free en la misma región de GCP. Las capas gratuitas cubren la demo con margen (Cloud Run regala 2 millones de solicitudes, 180,000 vCPU-segundos y 360,000 GB-segundos al mes; Atlas Free da 512 MB y MongoDB Search con hasta 3 índices), y la imagen es la misma que corre en local.

## Opciones consideradas

- Una instancia siempre encendida, con facturación por instancia: el programador interno funcionaría igual que en local, pero se paga todo el mes por una sincronización que dura segundos.
- Atlas Flex (de 8 a 30 USD al mes): queda de respaldo si alguna función de búsqueda no responde en Free.

## Consecuencias

- Con facturación por solicitud, Cloud Run solo asigna CPU mientras atiende una solicitud. Por eso, en la nube Cloud Scheduler llama `POST /api/v1/sync` cada 5 minutos, y el perfil `cloud` apaga el programador interno y la sincronización al arrancar.
- Los secretos viven en Secret Manager, y GitHub Actions entra a GCP con Workload Identity Federation, sin llaves JSON guardadas.
- La lista de acceso de Atlas queda abierta (0.0.0.0/0) porque Cloud Run no tiene IP de salida fija sin pagar Cloud NAT. Lo compensan credenciales fuertes y TLS obligatorio; es deuda técnica aceptada.
