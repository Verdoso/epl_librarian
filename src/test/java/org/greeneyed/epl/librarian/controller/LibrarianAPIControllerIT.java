package org.greeneyed.epl.librarian.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

/**
 * Tests de integración de la API REST con el servidor real arrancado. Con el
 * perfil {@code test} no se cargan datos de EPL, y el modo superportable hace
 * que las preferencias se guarden en el directorio de trabajo (ignorado por
 * git) en lugar del del usuario.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = { "superportable=true" })
@AutoConfigureTestRestTemplate
@ActiveProfiles("test")
class LibrarianAPIControllerIT {

  @Autowired
  private TestRestTemplate restTemplate;

  @Value("${server.address}")
  private String direccionServidor;

  @LocalServerPort
  private int port;

  private String lineaEstadoConHost(String host,
      String ruta) throws IOException {
    try (Socket socket = new Socket(InetAddress.getLoopbackAddress(), port);
        Writer salida = new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.US_ASCII);
        BufferedReader entrada = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII))) {
      socket.setSoTimeout(10_000);
      salida.write("GET " + ruta + " HTTP/1.1\r\nHost: " + host + "\r\nConnection: close\r\n\r\n");
      salida.flush();
      return entrada.readLine();
    }
  }

  private static HttpEntity<Void> conCabeceraAjax() {
    HttpHeaders cabeceras = new HttpHeaders();
    cabeceras.set("X-Requested-With", "XMLHttpRequest");
    return new HttpEntity<>(cabeceras);
  }

  private ResponseEntity<Map<String, Object>> getJson(String url) {
    return restTemplate.exchange(url, HttpMethod.GET, null, new ParameterizedTypeReference<Map<String, Object>>() {
    });
  }

  @Test
  void sumario_bibliotecaVacia_devuelveSumarioConCeroLibros() {
    ResponseEntity<Map<String, Object>> respuesta = getJson("/librarian/sumario");

    assertThat(respuesta.getStatusCode()).as("Código de respuesta del sumario")
        .isEqualTo(HttpStatus.OK);
    assertThat(respuesta.getBody()).as("El sumario de una biblioteca vacía debe tener cero libros")
        .containsEntry("libros", 0)
        .containsKey("fechaActualizacion");
  }

  @Test
  void libros_bibliotecaVacia_devuelvePaginaVacia() {
    ResponseEntity<Map<String, Object>> respuesta = getJson("/librarian/libros?numero_pagina=1&por_pagina=10&orden=POR_AUTOR&filtro_titulo=x");

    assertThat(respuesta.getStatusCode()).as("Código de respuesta de libros")
        .isEqualTo(HttpStatus.OK);
    assertThat(respuesta.getBody()).as("La página de una biblioteca vacía no debe tener resultados")
        .containsEntry("total", 0);
  }

  @Test
  void paginacion_sinNumeroPagina_usaPrimeraPagina() {
    for (String url : new String[] { "/librarian/libros", "/librarian/autores", "/librarian/generos", "/librarian/idiomas" }) {
      ResponseEntity<Map<String, Object>> respuesta = getJson(url);

      assertThat(respuesta.getStatusCode()).as("Sin numero_pagina, %s debe devolver la primera página", url)
          .isEqualTo(HttpStatus.OK);
      assertThat(respuesta.getBody()).as("Página vacía para %s", url)
          .containsEntry("total", 0);
    }
  }

  @Test
  void paginacion_valoresInvalidos_devuelvePeticionIncorrecta() {
    for (String url : new String[] { "/librarian/libros?numero_pagina=0", "/librarian/autores?por_pagina=-1", "/librarian/generos?numero_pagina=-2",
        "/librarian/idiomas?por_pagina=0", "/librarian/top_autores_propios?por_pagina=0" }) {
      ResponseEntity<String> respuesta = restTemplate.getForEntity(url, String.class);

      assertThat(respuesta.getStatusCode()).as("Paginación inválida en %s", url)
          .isEqualTo(HttpStatus.BAD_REQUEST);
    }
  }

  @Test
  void peticion_hostExterno_seRechazaPorDnsRebinding() throws IOException {
    for (String ruta : new String[] { "/librarian/sumario", "/librarian/", "/manage/health" }) {
      assertThat(lineaEstadoConHost("atacante.example.com:" + port, ruta)).as("Una petición a %s con host externo se debe rechazar", ruta)
          .contains(" 403 ");
    }
  }

  @Test
  void peticion_hostLocal_seAcepta() throws IOException {
    for (String host : new String[] { "localhost:" + port, "127.0.0.1:" + port }) {
      assertThat(lineaEstadoConHost(host, "/librarian/sumario")).as("Una petición con host %s se debe aceptar", host)
          .contains(" 200 ");
    }
  }

  @Test
  void servidor_configuracionPorDefecto_escuchaSoloEnLoopback() {
    assertThat(direccionServidor).as("El servidor solo debe escuchar en la interfaz local")
        .isEqualTo("127.0.0.1");
  }

  @Test
  void peticionPost_sinCabeceraAjax_seRechaza() {
    for (String url : new String[] { "/librarian/exit", "/librarian/updateData", "/librarian/updateCalibre",
        "/librarian/preferences/fecha_base?fechaBase=0", "/librarian/preferences/descarte?id=1&descartado=true" }) {
      ResponseEntity<String> respuesta = restTemplate.postForEntity(url, null, String.class);

      assertThat(respuesta.getStatusCode()).as("Un POST sin cabecera a %s se debe rechazar", url)
          .isEqualTo(HttpStatus.FORBIDDEN);
    }
  }

  @Test
  void accionesQueModificanEstado_peticionGet_noEstanPermitidas() {
    for (String url : new String[] { "/librarian/exit", "/librarian/updateData", "/librarian/updateCalibre" }) {
      ResponseEntity<String> respuesta = restTemplate.getForEntity(url, String.class);

      assertThat(respuesta.getStatusCode()).as("Un GET a %s no debe ejecutar la acción", url)
          .isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
    }
  }

  @Test
  void updateCalibre_postConCabeceraAjax_devuelveOk() {
    ResponseEntity<String> respuesta = restTemplate.exchange("/librarian/updateCalibre", HttpMethod.POST, conCabeceraAjax(), String.class);

    assertThat(respuesta.getStatusCode()).as("Un POST con la cabecera se debe aceptar")
        .isEqualTo(HttpStatus.OK);
  }

  @Test
  void actuator_perfilPorDefecto_exponeSoloHealthEInfo() {
    assertThat(restTemplate.getForEntity("/manage/health", String.class)
        .getStatusCode()).as("El endpoint health debe estar expuesto")
        .isEqualTo(HttpStatus.OK);
    for (String url : new String[] { "/manage/env", "/manage/configprops", "/manage/loggers", "/manage/mappings" }) {
      assertThat(restTemplate.getForEntity(url, String.class)
          .getStatusCode()).as("%s no debe estar expuesto", url)
          .isEqualTo(HttpStatus.NOT_FOUND);
    }
  }

  @Test
  void libros_ordenInexistente_devuelvePeticionIncorrecta() {
    ResponseEntity<String> respuesta = restTemplate.getForEntity("/librarian/libros?numero_pagina=1&orden=INEXISTENTE", String.class);

    assertThat(respuesta.getStatusCode()).as("Una ordenación inexistente debe ser rechazada")
        .isEqualTo(HttpStatus.BAD_REQUEST);
  }

  @Test
  void elementos_bibliotecaVacia_devuelvenPaginasVacias() {
    for (String url : new String[] { "/librarian/autores?numero_pagina=1", "/librarian/generos?numero_pagina=1&orden=POR_LIBROS",
        "/librarian/idiomas?numero_pagina=1&desc=true", "/librarian/top_autores_propios", "/librarian/top_idiomas_propios",
        "/librarian/top_generos_propios" }) {
      ResponseEntity<Map<String, Object>> respuesta = getJson(url);

      assertThat(respuesta.getStatusCode()).as("Código de respuesta de %s", url)
          .isEqualTo(HttpStatus.OK);
      assertThat(respuesta.getBody()).as("Página vacía para %s", url)
          .containsEntry("total", 0);
    }
  }

  @Test
  void fechaBase_guardarYLeer_devuelveFechaGuardada() {
    long fechaMillis = LocalDate.of(2023, 5, 17)
        .atStartOfDay(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli();

    ResponseEntity<String> guardado = restTemplate.exchange("/librarian/preferences/fecha_base?fechaBase={fecha}", HttpMethod.POST, conCabeceraAjax(),
        String.class, fechaMillis);
    ResponseEntity<Long> leido = restTemplate.getForEntity("/librarian/preferences/fecha_base", Long.class);

    assertThat(guardado.getStatusCode()).as("Código de respuesta al guardar la fecha base")
        .isEqualTo(HttpStatus.OK);
    assertThat(leido.getBody()).as("La fecha base leída debe coincidir con la guardada")
        .isEqualTo(fechaMillis);
  }

  @Test
  void valoresPorDefecto_cualquierEstado_devuelveOk() {
    ResponseEntity<Map<String, Object>> respuesta = getJson("/librarian/preferences/valores_por_defecto");

    assertThat(respuesta.getStatusCode()).as("Código de respuesta de los valores por defecto")
        .isEqualTo(HttpStatus.OK);
    assertThat(respuesta.getBody()).as("Los valores por defecto deben incluir todos los marcados")
        .containsKeys("idiomasPreferidosMarcado", "autoresPreferidosMarcado", "generosPreferidosMarcado", "descartadosOcultosMarcado",
            "soloNoEnPropiedadMarcado");
  }

  @Test
  void paginaPrincipal_peticionGet_devuelveHtml() {
    ResponseEntity<String> respuesta = restTemplate.getForEntity("/librarian/", String.class);

    assertThat(respuesta.getStatusCode()).as("Código de respuesta de la página principal")
        .isEqualTo(HttpStatus.OK);
    assertThat(respuesta.getBody()).as("La página principal debe ser HTML")
        .containsIgnoringCase("<html");
  }

  private static HttpEntity<String> datosLibroJson(boolean conCabeceraAjax) {
    HttpHeaders cabeceras = new HttpHeaders();
    cabeceras.setContentType(org.springframework.http.MediaType.APPLICATION_JSON);
    if (conCabeceraAjax) {
      cabeceras.set("X-Requested-With", "XMLHttpRequest");
    }
    return new HttpEntity<>("{\"puntuacion\":4,\"notas\":\"Muy bueno\"}", cabeceras);
  }

  @Test
  void guardaDatosLibroCalibre_sinCabeceraAjax_devuelveProhibido() {
    ResponseEntity<String> respuesta = restTemplate.exchange("/librarian/calibre/libros/{uuid}/datos", HttpMethod.PUT, datosLibroJson(false),
        String.class, "0f8b7c2e-3d4a-4b5c-9d6e-7f8091a2b3c4");

    assertThat(respuesta.getStatusCode()).as("Un PUT sin la cabecera de protección CSRF se debe rechazar")
        .isEqualTo(HttpStatus.FORBIDDEN);
  }

  @Test
  void guardaDatosLibroCalibre_libroQueNoEstaEnCalibre_devuelveNoEncontrado() {
    ResponseEntity<String> respuesta = restTemplate.exchange("/librarian/calibre/libros/{uuid}/datos", HttpMethod.PUT, datosLibroJson(true),
        String.class, "0f8b7c2e-3d4a-4b5c-9d6e-7f8091a2b3c4");

    assertThat(respuesta.getStatusCode()).as("Sin Calibre ningún uuid corresponde a un libro")
        .isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void guardaDatosLibroCalibre_uuidNoValido_devuelvePeticionIncorrecta() {
    ResponseEntity<String> respuesta = restTemplate.exchange("/librarian/calibre/libros/{uuid}/datos", HttpMethod.PUT, datosLibroJson(true),
        String.class, "no-es-un-uuid");

    assertThat(respuesta.getStatusCode()).as("Un uuid mal formado se debe rechazar")
        .isEqualTo(HttpStatus.BAD_REQUEST);
  }
}
