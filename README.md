# Turnero

Aplicación local para gestionar turnos rotativos por usuario y calcular la remuneración del período. Incluye calendario mensual/anual, bucle automático, feriados y liquidación de sueldo.

## Requisitos

- Java 17
- MySQL con una base de datos llamada `turnero`
- Maven Wrapper incluido (`mvnw` / `mvnw.cmd`)

## Configuración

Editar `src/main/resources/application.properties`:

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/turnero
spring.datasource.username=root
spring.datasource.password=
server.port=8080
server.servlet.context-path=/turnero
turnero.admin.email=admin@turnero.local
turnero.admin.password=admin123
```

Las credenciales del administrador también se pueden pasar por variables de entorno, sin tocar el archivo:

```powershell
$env:TURNERO_ADMIN_EMAIL="admin@turnero.local"
$env:TURNERO_ADMIN_PASSWORD="admin123"
```

En el primer arranque se crea el usuario administrador (id `1`), se guarda la contraseña con BCrypt y se le generan los turnos por defecto: Mañana, Tarde, Noche y Libre.

## Ejecutar

```powershell
.\mvnw.cmd spring-boot:run
```

- Calendario: http://localhost:8080/turnero/
- Calculadora: http://localhost:8080/turnero/calcular
- Usuarios (solo ADMIN): http://localhost:8080/turnero/admin

Desde el celular, en la misma WiFi:

```text
http://<IP-DE-LA-PC>:8080/turnero/
```

## Usuarios y seguridad

- El acceso es obligatorio: no hay registro público.
- Usuario inicial: `admin@turnero.local` / contraseña `admin123`.
- El administrador crea los demás usuarios desde `/admin`, con nombre, email y contraseña inicial.
- Cada usuario ingresa con el email y la contraseña que le da el administrador.
- El administrador puede resetear la contraseña de cualquier usuario desde la misma pantalla.
- Las contraseñas se guardan con BCrypt, hay protección CSRF y el `usuarioId` se toma de la sesión autenticada, nunca de la URL.

> Para exponer la app fuera de la PC se recomienda agregar HTTPS. Para una futura APK se puede sumar login con GoogleOAuth y una lista de emails autorizados.

## Funcionalidades

- Calendario mensual y anual. Un click en un día abre el popup de turnos.
- Bucle automático: se marca el patrón en el calendario y se replica hasta el `31/12` del año visible.
- Mínimo del ciclo: **14 días** con 1 o 2 turnos distintos, **21 días** con 3 o más.
- Los días sin marcar dentro del ciclo quedan libres.
- **Aplicar bucle** limpia exclusiones anteriores y reconstruye el patrón completo.
- **Eliminar bucle y turnos** borra la configuración y todas las asignaciones desde el inicio del ciclo; los feriados no se tocan.
- Feriados trabajados y no trabajados. Cada feriado aporta 8 hs al valor hora normal, editable en la calculadora.
- Calculadora: valor por hora editable, nocturno de 21:00 a 06:00 con recargo editable (13 % por defecto), antigüedad del 1 % del sueldo por año, descuento y bono adicional.
- El resultado del cálculo no se guarda: se calcula y se muestra, sin historial.

## Pruebas

```powershell
.\mvnw.cmd test
```
