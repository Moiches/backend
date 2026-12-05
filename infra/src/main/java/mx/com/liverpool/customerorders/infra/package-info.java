/**
 * La infraestructura de AWS de la demo en la nube, como un stack de AWS CDK (ADR-0015 y ADR-0016).
 *
 * <p>Quien administra la cuenta lo despliega desde su máquina con {@code cdk deploy}. GitHub
 * Actions no toca la infraestructura: solo publica la imagen y corre el documento de despliegue.
 */
package mx.com.liverpool.customerorders.infra;
