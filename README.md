# Gestión de pedidos (demo2)

Aplicación de escritorio Java Swing (patrón MVC) para gestionar los pedidos de `orders.json`:
listarlos, consultarlos (con totales en euros y dólares), crearlos, editarlos y borrarlos.

## Casos de uso
- **Listar pedidos:** al abrir la app, el panel *Pedidos* de la izquierda muestra los IDs de todos los pedidos.
  Al hacer clic en uno se muestra su detalle.
- **Buscar pedido:** escribir el ID (no distingue mayúsculas) y pulsar *Buscar* o Intro.
- **Crear pedido:** botón *Nuevo pedido*. Se abre un formulario con el ID y una tabla de artículos
  (nombre, cantidad, precio unitario, descuento %). El ID tiene que ser **único**: si ya existe, se avisa
  y el formulario sigue abierto para corregirlo.
- **Borrar pedido:** seleccionar el pedido (o escribir su ID) y pulsar *Borrar*. Se pide confirmación.
- **Editar pedido:** con un pedido en el detalle, pulsar *Editar pedido*. Solo se pueden cambiar la **cantidad**
  y el **descuento** de cada artículo (el ID, el nombre y el precio son de solo lectura; para otros cambios,
  borrar el pedido y crearlo de nuevo).

## Base de datos (`orders.json`)
Los pedidos se guardan en el fichero `orders.json` **de la carpeta desde la que se ejecuta la app**
(desde el IDE, la raíz del repo; con `java -jar`, la carpeta actual).
- Si no existe, al arrancar se crea copiando los datos iniciales de `src/main/resources/orders.json`.
- Al arrancar se carga en memoria. Cada alta, edición o baja actualiza la lista en memoria y **sobrescribe el fichero**
  con la lista completa, así que los cambios siguen ahí al volver a ejecutar. Se escribe primero en un temporal
  que luego sustituye al fichero, para que un fallo no lo deje a medias.
- Para volver a los datos iniciales, borrar ese `orders.json` (está en `.gitignore`).

## Requisitos
- Java 17+ (para ejecutar) y Maven (para compilar).

## Estructura
```
src/main/java/demo2/
  Main.java                    arranque
  model/    article, order     datos y cálculo de importes
  repository/OrderRepository   lectura/escritura de orders.json (alta, baja, edición)
  view/     OrderView          ventana Swing y formularios de alta/edición (icono: resources/app.png)
  controller/OrderController   listar, buscar, crear, editar y borrar pedidos
  service/  ExchangeRateService  tipo de cambio EUR/USD
src/main/resources/            orders.json (datos iniciales), app.png
```

## Compilar y ejecutar
```bash
mvn clean package
java -jar target/demo2-2.0.jar
```
El jar generado es ejecutable (incluye dependencias y `Main-Class` vía `maven-shade-plugin`),
por lo que también se abre con doble clic si Java 17+ está instalado.

## Tipo de cambio EUR/USD

El tipo de cambio varía, así que **no se guarda como constante**: se consulta a un servicio externo
cada vez que se muestra un pedido (valor en el momento de visualización).

- **Servicio:** [Frankfurter](https://frankfurter.dev) (datos del Banco Central Europeo), gratuito y sin clave de API:
  `https://api.frankfurter.dev/v1/latest?base=EUR&symbols=USD` → `{"rates":{"USD":1.16...}}`.
- **Implementación:** `ExchangeRateService` usa `java.net.http.HttpClient` (incluido en el JDK 17, sin dependencias nuevas)
  y Jackson (ya usado en el proyecto) para leer `rates.USD`. Timeouts de 3-4 s.
- **Sin bloquear la interfaz:** `OrderController` hace la llamada en un `SwingWorker` (hilo de fondo).
- **Tolerancia a fallos:** si no hay red, hay timeout, error HTTP o JSON inesperado, se usa un valor de respaldo
  (`FALLBACK_RATE`) y la ventana lo indica: «servicio no disponible, se usa el valor de respaldo».
- **Alternativas descartadas:** APIs que exigen clave (exchangerate-api, Open Exchange Rates), porque no podemos
  publicar claves en un repositorio; y cachear el valor, porque el enunciado pide el cambio en el momento de visualización.
- **Test:** `ExchangeRateServiceTest` prueba el parseo de la respuesta sin necesidad de red.

## Release
El workflow `.github/workflows/main.yml` publica una release en GitHub (`v<versión>`) con el jar ejecutable
cuando un push a `main` modifica `pom.xml` (cambiar `<version>` para nueva release).
