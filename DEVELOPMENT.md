# Trucos para el desarrollo de la versión nativa

## Para actualizar los descriptores necesarios para generar la imagen
Para actualizar los descriptores hace falta ejecutar la aplicación con Graal VM 25 (o posterior) y configurar el agente para que escriba los descritores en el sitio donde el plugin de la generación del nativo los encontrará.
Así pues, lo primero es generar un .jar del nativo ejecutable y una vez hecho, acceder al directorio target y, suponiendo que GRAAL_HOME contiene el path a la versión de Graal instalada, ejecutar algo asi como (cambiando la versión correspondiente al jar):

`$epl-librarian\target>%GRAAL_HOME%\bin\java -agentlib:native-image-agent=config-output-dir=../src/main/resources/META-INF/native-image/ -jar epl_librarian-1.17.10-SNAPSHOT.jar`

El agente de GraalVM 25 genera un único fichero, `reachability-metadata.json`, que sustituye a los antiguos `reflect-config.json`, `resource-config.json`, etc. Para añadir lo que se registre en una segunda ejecución sin perder lo anterior, se usa `config-merge-dir` en lugar de `config-output-dir`.


## Para generar la versión nativa
Para generar el nativo necesitamos una consola de tipo "x64 Native Tools Command Prompt" (no basta un simple "command prompt"). Establecemos como JDK a GralVM a través de JAVA_HOME y luego podemos ejecutar los comandos maven para empaquetar la aplicación, por si acaso no lo está antes, y luego generar el nativo. Por ejemplo:

```
set JAVA_HOME=%GRAAL_HOME%
mvn -Pdeployment -DskipTests -Dassembly.skipAssembly=true package
mvn -DskipTests -Dassembly.skipAssembly=true -Pnative native:compile
```

## Para generar la imagen docker
Para generar la imagen docker podemos crear una imagen en local, para lo cual necesitamos tener docker instalado en nuestra maquina, o podemos cargar una imagen docker directamente en un registro de docker remoto (por defecto docker.io). Igualmente, hará falta un usuario/clave del registro del que obtendremos la imagen base (por defecto ahora eclipse-temurin:21) y al que subiremos la imagen resultado, en caso de que eso sea lo que queremos hacer. El usuario y la clave del registro se pasan como propiedades de maven, así que podemos hacer algo así como:

### Para construir la imagen desde cero y subirla a nuestro docker local
```
mvn -Pdeployment -Pdocker -Djib.from.auth.username=usuario_del_registro -Djib.from.auth.password=password_del_registro -Djib.to.auth.username=usuario_del_registro -Djib.to.auth.password=password_del_registro compile jib:dockerBuild
```

### Para construir la imagen desde cero y subirla al registro remoto
```
mvn -Pdeployment -Pdocker -Djib.from.auth.username=usuario_del_registro -Djib.from.auth.password=password_del_registro -Djib.to.auth.username=usuario_del_registro -Djib.to.auth.password=password_del_registro compile jib:build
```

## Tests e2e de la interfaz

Los tests e2e arrancan la aplicación real con una biblioteca de prueba y manejan la interfaz con un navegador Chromium a través de [Playwright para Java](https://playwright.dev/java/). Cubren la pantalla principal, el menú, la biblioteca (paginación, ordenación, filtros, favoritos, novedades, detalle, descartes), las listas de autores, géneros e idiomas, los gráficos y las acciones del sumario.

Están en `src/test/java/org/greeneyed/epl/librarian/e2e` y solo se ejecutan con el perfil `e2e`, que además compila el frontend:

```
mvn -Pe2e verify
```

La primera vez, Playwright descarga Chromium en su caché de usuario (`%LOCALAPPDATA%\ms-playwright` en Windows, `~/.cache/ms-playwright` en Linux).

Si el frontend ya está compilado, se pueden lanzar solo los tests e2e, o una clase concreta:

```
mvn -Pe2e -Dskip.installnodenpm -Dskip.npm -Dskip.webpack test-compile failsafe:integration-test@e2e failsafe:verify@e2e
mvn -Pe2e -Dskip.installnodenpm -Dskip.npm -Dskip.webpack -Dit.test=BibliotecaE2EIT test-compile failsafe:integration-test@e2e failsafe:verify@e2e
```

Para ver el navegador mientras se ejecutan, se añade `-De2e.headless=false` y, para ir más despacio, `-De2e.slowmo=500` (milisegundos entre acciones).

Algunos detalles a tener en cuenta:

* **Aislamiento:** se ejecutan con `target/e2e` como directorio de trabajo, así que no tocan las preferencias del usuario. Antes de cada test se restablecen las preferencias y se vuelve a cargar la biblioteca de prueba (`DatosPruebaE2E`).
* **Sin Internet:** el navegador bloquea cualquier petición que no vaya al servidor local. Las acciones con efectos externos (cerrar la aplicación, sincronizar con Calibre, recargar desde ePubLibre) se prueban simulando la respuesta del servidor.
* **Fallos:** si un test falla, en `target/e2e-traces` quedan una captura de pantalla y la traza de Playwright. Al empezar cada ejecución se borran las capturas, trazas y resultados de la anterior (`target/failsafe-reports-e2e`), para que un fallo antiguo no haga fallar la siguiente ejecución. La traza se puede abrir en https://trace.playwright.dev (se procesa en el propio navegador) o con `mvn exec:java -Dexec.classpathScope=test -Dexec.mainClass=com.microsoft.playwright.CLI -Dexec.args="show-trace target/e2e-traces/<test>.zip"`.
* **Errores JavaScript:** un test también falla si la página lanza una excepción JavaScript no controlada.

### Migración del frontend

Los tests no usan selectores directamente: pasan por los objetos de página de `e2e/paginas` (`PaginaPrincipal`, `SeccionBiblioteca`, `SeccionElementos`, `SeccionGraficos`, `Tabla`...). Los selectores que dependen de Buefy están concentrados en esas clases, así que al migrar la interfaz debería bastar con adaptarlas y volver a pasar los tests.

Los tests describen el comportamiento actual, peculiaridades incluidas, que se explican en el Javadoc de cada test.

## Lista inicial de países de los autores

El fichero `src/main/resources/paises-autores.tsv.gz` contiene el país de los autores del catálogo, obtenido de Wikidata. Los autores que tienen nacionalidad en el directorio de autores de ePubLibre tienen esa nacionalidad, con el estado `MANUAL`, porque es una selección manual y más fiable que la búsqueda en Wikidata; se cargaron una sola vez, sin código en el proyecto, y las correcciones posteriores se hacen como cualquier otra corrección manual (ver más abajo). Se incluye en la aplicación para que cada usuario no tenga que buscar todos los autores desde cero: los autores de la lista no se vuelven a buscar, y solo se consultan en Wikidata los nuevos.

Se genera con `GeneradorSemillaPaisesAutores` (en los tests), que lee el backup del catálogo más reciente (`Libros*.epl_bck` del directorio temporal, que deja la aplicación al arrancar) y busca solo los autores que todavía no están en la lista:

```
mvn -Pcli test-compile exec:java -Dexec.classpathScope=test -Dexec.mainClass=org.greeneyed.epl.librarian.services.GeneradorSemillaPaisesAutores
```

Opciones (en `-Dexec.args="..."`):

* `--catalogo <fichero>`: backup del catálogo que se usa en lugar del más reciente.
* `--semilla <fichero>`: lista de partida (por defecto, la de `src/main/resources`).
* `--salida <fichero>`: dónde se escribe la lista (por defecto, sobre la de partida).
* `--muestra <n>`: busca solo `n` autores al azar, para probar.
* `--reintenta`: vuelve a buscar los autores no encontrados o ambiguos.
* `--continentes <fichero>`: lista de continentes que se completa (por defecto, `src/main/resources/continentes.tsv`).
* `--pausa <ms>`: pausa entre lotes de consultas (por defecto, 1000).

La lista se guarda cada pocos lotes, así que si se interrumpe se puede volver a lanzar y continúa donde lo dejó.

Para corregir autores de la lista, se arranca la aplicación en desarrollo con la propiedad `-Dactualizar_paises_autores=src/main/resources/paises-autores.tsv.gz` y se fija el país a mano desde la columna País de Autores. La corrección se guarda en la lista con el estado `MANUAL`: el generador no la vuelve a buscar y, en la próxima versión, los usuarios recibirán el país corregido. Si se borra un país corregido, el autor se quita de la lista para que el generador lo vuelva a buscar en Wikidata. Los países nuevos que aparezcan así se añaden a la lista de continentes como cualquier otro (ver la sección siguiente).

## Lista de continentes de los países

El fichero `src/main/resources/continentes.tsv` contiene el continente de cada país de los autores y se incluye en la aplicación. Es un fichero de texto con una línea por país: país, continentes separados por comas (vacío si no tiene) y estado. Tiene prioridad sobre lo que cada usuario encuentre en Wikidata.

* `REVISADO`: revisado a mano. Los países que se extienden por varios continentes se asignan al de su capital (Rusia y la Unión Soviética a Europa, Turquía a Asia, el Imperio otomano a Europa...).
* `ENCONTRADO` / `NO_ENCONTRADO`: añadido automáticamente desde Wikidata y pendiente de revisar. Al revisarlo, hay que pasarlo a `REVISADO`.

Los países nuevos se añaden de dos maneras:

* Al generar la lista inicial de países de los autores, `GeneradorSemillaPaisesAutores` añade los países que falten.
* Al arrancar la aplicación en desarrollo con la propiedad `-Dactualizar_continentes=src/main/resources/continentes.tsv`, después de buscar los autores nuevos se añaden al fichero los países de los autores que no estén en él, incluidos los fijados a mano.

Antes de cada versión hay que revisar las líneas que no estén en `REVISADO`: el test `ListaContinentesTest` falla si la lista tiene países sin revisar o si falta algún país de la lista inicial de autores.

## Referencias

* https://docs.spring.io/spring-boot/docs/current/reference/html/native-image.html
* https://www.graalvm.org/22.2/reference-manual/native-image/guides/build-spring-boot-app-into-native-executable/
* https://developer.okta.com/blog/2022/04/22/github-actions-graalvm#the-environmental-impact-of-graalvm-builds
* https://www.infoq.com/articles/native-java-spring-boot/
* https://blogs.oracle.com/java/post/go-native-with-spring-boot-3-and-graalvm
