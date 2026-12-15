# Calculadora PVPC

Aplicación web para estimar cuánto pagarías al mes por la luz con la tarifa **PVPC** (Precio Voluntario para el Pequeño Consumidor) y comparar ese coste con el de los **cinco meses anteriores**, usando el mismo consumo mensual.

Los precios se obtienen de la API pública de **ESIOS** (Red Eléctrica de España). Si no hay token configurado, la aplicación funciona en **modo demo** con precios simulados para que se pueda probar sin depender de servicios externos.

## Funcionalidades

- Cálculo del coste mensual a partir de los kWh introducidos por el usuario.
- Cálculo del coste con un **CSV de consumo horario**: cada tramo se cobra a su precio PVPC real.
- Precio medio PVPC del mes calculado como media aritmética de los precios horarios.
- Histórico de los **5 meses anteriores** aplicando el mismo consumo.
- Gráfico y tabla comparativa de los últimos 6 meses.
- Caché local en **SQLite** para no repetir descargas de ESIOS.
- Modo demo automático si no hay token o si ESIOS no responde.
- API REST documentada y tests unitarios.

## Stack

- **Java 21**
- **Maven** (incluye Maven Wrapper)
- **Spring Boot 3.3**
- **Spring Web**, **Spring JDBC**, **Bean Validation**
- **SQLite** como base de datos local
- Frontend en HTML, CSS y JavaScript sin dependencias externas

## Requisitos

- Java 21 instalado (`java -version`).
- No hace falta instalar Maven: el proyecto incluye `mvnw` / `mvnw.cmd`.

## Arranque rápido

En Windows (PowerShell):

```powershell
.\mvnw.cmd spring-boot:run
```

En Linux/macOS:

```bash
./mvnw spring-boot:run
```

La aplicación queda disponible en:

```text
http://localhost:8080
```

Para cambiar el puerto:

```powershell
$env:PORT = "9090"
.\mvnw.cmd spring-boot:run
```

## Configuración de ESIOS

La API de ESIOS exige un token personal. Puedes solicitarlo en <https://api.esios.ree.es>.

1. Copia el archivo de ejemplo:

   ```powershell
   Copy-Item .env.example .env
   ```

2. Edita `.env` y rellena el token:

   ```dotenv
   ESIOS_API_TOKEN=tu_token_aqui
   ```

3. Arranca la aplicación. Si hay token configurado, la cabecera mostrará **Token ESIOS configurado**; si no, aparecerá **Modo demo**. Si el token no es válido o ESIOS no responde, el resultado se marcará como **Datos demo** y se avisará en la tarjeta del resultado.

También puedes definir las variables directamente en el entorno:

```powershell
$env:ESIOS_API_TOKEN = "tu_token_aqui"
$env:PVPC_DB_PATH = "pvpc.db"
.\mvnw.cmd spring-boot:run
```

### Variables disponibles

| Variable          | Valor por defecto | Descripción                                      |
|-------------------|-------------------|--------------------------------------------------|
| `ESIOS_API_TOKEN` | vacío             | Token personal de la API de ESIOS.               |
| `PVPC_DB_PATH`    | `pvpc.db`         | Ruta del archivo SQLite.                         |
| `PORT`            | `8080`            | Puerto HTTP del servidor.                        |

## Cómo se calcula

Para cada mes:

1. Se descargan los precios horarios del indicador **1001** de ESIOS para la zona **8741 (Península)**.
2. ESIOS devuelve los valores en **€/MWh**; la aplicación los convierte a **€/kWh** dividiendo entre 1000.
3. Se calcula la media aritmética de todos los precios horarios del mes.
4. El coste estimado es:

   ```text
   coste = consumo mensual (kWh) × precio medio PVPC (€/kWh)
   ```

5. Se repite el cálculo con el mismo consumo para los 5 meses anteriores.

### Ejemplo

Si el precio medio de un mes es `0,1200 €/kWh` y el consumo es `300 kWh`:

```text
300 × 0,1200 = 36,00 €
```

## Calcular con un CSV horario

Además del cálculo mensual con consumo manual, la interfaz permite subir un CSV con el
consumo hora a hora. En este modo cada tramo se cobra con el precio PVPC de su propia hora,
no con la media del mes, y además del total se muestra el resumen diario y el detalle de
cada tramo.

Formato esperado (la cabecera es opcional):

```csv
fecha_hora,consumo_kwh
2026-01-01T00:00:00+01:00,0.21
2026-01-01T01:00:00+01:00,0.16
```

El parser está pensado para archivos reales y admite:

- coma, punto y coma o tabulador como separador de columnas;
- coma o punto decimal, incluidos valores con miles (`1.234,5`);
- BOM UTF-8, líneas vacías y comentarios que empiezan por `#`;
- archivos con cabecera o sin ella, y nombres de columna en español o en inglés
  (`fecha`/`datetime`, `consumo`/`consumption`);
- fechas ISO con zona (`2026-01-01T00:00:00+01:00`), ISO local
  (`2026-01-01 00:00:00`, `2026-01-01T00:00`) o `dd/MM/yyyy HH:mm`; si no traen zona se
  interpretan como hora de Madrid;
- cualquier periodo: no hace falta que empiece el día 1 a las 00:00 ni que sea un mes
  completo. Puede cruzar meses, hasta un máximo de 366 días y 10 000 filas.

Los minutos se redondean a la hora en punto, porque los precios PVPC son horarios. Si el
archivo repite una misma hora (por ejemplo, las horas locales repetidas en el cambio de
hora de octubre) los consumos se suman; si una hora local no existe (cambio de marzo), se
asigna a la hora siguiente. Las horas sin precio (horas futuras del mes en curso o huecos
de ESIOS) se muestran como «sin precio» y no se incluyen en el total, que se calcula con
el consumo que sí tiene precio.

## API REST

### Calcular PVPC

```http
GET /api/calcular?consumoKwh=300&mes=2026-11
```

Parámetros:

- `consumoKwh` (obligatorio): consumo mensual en kWh, mayor que 0 y menor o igual a 100000.
- `mes` (opcional): mes en formato `AAAA-MM`. Si se omite, se usa el mes actual.

Respuesta de ejemplo:

```json
{
  "mes": "2026-11",
  "etiqueta": "Nov 2026",
  "consumoKwh": 300.0,
  "precioMedioEurKwh": 0.1234,
  "costeEstimadoEur": 37.02,
  "fuente": "ESIOS",
  "historico": [
    {
      "mes": "2026-06",
      "etiqueta": "Jun 2026",
      "precioMedioEurKwh": 0.1102,
      "costeEstimadoEur": 33.06,
      "fuente": "ESIOS"
    }
  ]
}
```

El array `historico` contiene 5 elementos, del mes más antiguo al más reciente.

### Calcular con un CSV horario

```http
POST /api/calcular-csv
Content-Type: multipart/form-data

archivo=@consumo-ejemplo-enero-2026.csv
```

El archivo se envía en el campo `archivo` (máximo 5 MB, extensión `.csv` o `.txt`).
Respuesta resumida:

```json
{
  "archivo": "consumo-ejemplo-enero-2026.csv",
  "desde": "jue 1 ene 2026, 00:00",
  "hasta": "sáb 31 ene 2026, 23:00",
  "periodo": "jue 1 ene 2026, 00:00 — sáb 31 ene 2026, 23:00",
  "consumoTotalKwh": 349.95,
  "costeTotalEur": 55.61,
  "precioMedioEurKwh": 0.15891,
  "horas": 744,
  "horasConPrecio": 744,
  "horasSinPrecio": 0,
  "fuente": "ESIOS",
  "tramos": [
    {
      "fechaHora": "2026-01-01T00:00:00+01:00",
      "etiqueta": "jue 1 ene 2026, 00:00",
      "consumoKwh": 0.21,
      "precioEurKwh": 0.12345,
      "costeEur": 0.0259,
      "fuente": "ESIOS"
    }
  ],
  "dias": [
    {
      "fecha": "2026-01-01",
      "etiqueta": "1 ene 2026",
      "consumoKwh": 7.4,
      "costeEur": 1.52,
      "precioMedioEurKwh": 0.20541,
      "horas": 24,
      "horasConPrecio": 24
    }
  ]
}
```

`fuente` puede ser `ESIOS`, `DEMO`, `MIXTA` (conviven precios reales y simulados) o
`SIN DATOS`. Los valores del ejemplo son ilustrativos salvo el consumo total, que
corresponde al CSV de ejemplo incluido en el repositorio.

Si el CSV no se puede interpretar, la API responde `400` con un mensaje que indica las
líneas problemáticas.

### Estado de la fuente de datos

```http
GET /api/estado
```

```json
{
  "modo": "DEMO",
  "tokenConfigurado": false,
  "geoId": 8741
}
```

## Modo demo

Si no hay token o ESIOS no responde, se generan precios simulados con un perfil horario realista:

- precios más bajos de madrugada,
- valle en las horas centrales del día,
- puntas por la mañana y al final de la tarde,
- ligera variación estacional y de fin de semana.

Los precios demo son deterministas: para el mismo mes y hora siempre se obtiene el mismo valor, de modo que el histórico es coherente. En la interfaz se identifican con la etiqueta **DEMO**.

## Base de datos

Al arrancar se crea automáticamente el archivo SQLite (`pvpc.db` por defecto) con la tabla `pvpc_precios`:

| Columna            | Tipo    | Descripción                              |
|--------------------|---------|------------------------------------------|
| `id`               | INTEGER | Clave primaria.                          |
| `geo_id`           | INTEGER | Zona geográfica de ESIOS (8741).         |
| `fecha_hora_utc`   | INTEGER | Instante UTC en segundos desde epoch.    |
| `precio_eur_kwh`   | REAL    | Precio en €/kWh.                         |
| `fuente`           | TEXT    | `ESIOS` o `DEMO`.                        |
| `actualizado_en`   | INTEGER | Momento de la última actualización.      |

Los meses pasados se cachean y no se vuelven a descargar si están completos. El mes actual se consulta de nuevo para incorporar las últimas horas publicadas.

## Estructura del proyecto

```text
CalculadoraPVPC/
├── pom.xml
├── mvnw / mvnw.cmd
├── .env.example
├── src/main/java/com/sergio/calculadorapvpc/
│   ├── CalculadoraPvpcApplication.java
│   ├── client/          # Cliente y parser de ESIOS
│   ├── config/          # Propiedades, reloj y RestClient
│   ├── domain/          # Modelo del dominio
│   ├── exception/       # Excepciones de negocio
│   ├── repository/      # Acceso a SQLite con JdbcTemplate
│   ├── service/         # Cálculo, caché y generación demo
│   └── web/             # Controlador REST, DTO y manejo de errores
├── src/main/resources/
│   ├── application.yml
│   ├── schema.sql
│   └── static/          # Interfaz web
└── src/test/java/       # Tests unitarios
```

## Tests

```powershell
.\mvnw.cmd test
```

Se cubren:

- parseo de respuestas de ESIOS y filtrado por zona,
- generación determinista de precios demo,
- cálculo del coste y del histórico de 5 meses,
- caché y fallback a modo demo,
- validación de meses futuros y consumos no válidos,
- parseo de CSV: separadores, decimales, BOM, cabecera, fechas con y sin zona, rangos
  parciales, horas repetidas y errores por línea,
- cálculo hora a hora con precios por tramo y tratamiento de horas sin precio.

## Limitaciones

- El cálculo usa el **precio medio** del mes, no un perfil horario de consumo real. Un consumidor que concentre el consumo en horas caras pagará más que la estimación.
- En el modo CSV el cálculo sí es hora a hora, pero las horas sin precio PVPC disponible (futuras o con huecos) no se incluyen en el total y se informan por separado.
- El resultado actual calcula el coste de la **energía consumida**; no es todavía el importe final de una factura. No incluye el **término de potencia**, impuestos, alquiler del contador ni otros cargos fijos.
- El PVPC puede tener precios negativos en algunas horas; la media mensual puede verse afectada por ellos.
- La disponibilidad de los datos depende de ESIOS y de que el token sea válido.

## Trabajo pendiente

- Implementar el cálculo de la **factura resultante completa**, además del coste de la energía consumida que calcula actualmente la aplicación.
- Para ello habrá que incorporar los demás conceptos de la factura —por ejemplo, potencia contratada, impuestos, alquiler del contador y otros cargos aplicables— y aplicar las condiciones vigentes para el periodo facturado.
- Hasta que se implemente esta funcionalidad, los importes mostrados son una estimación del coste de la energía y no deben interpretarse como el total de una factura eléctrica.

## Licencia

Proyecto académico. Los datos son propiedad de Red Eléctrica de España y se usan a través de su API pública.
