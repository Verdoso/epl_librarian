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
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

/**
 * Tests d'integració de l'API REST amb el servidor real arrencat. Amb el perfil
 * {@code test} no es carreguen dades d'EPL, i el mode superportable fa que les
 * preferències es desin al directori de treball (ignorat per git) en lloc del
 * de l'usuari.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = { "superportable=true" })
@ActiveProfiles("test")
class LibrarianAPIControllerIT {

  @Autowired
  private TestRestTemplate restTemplate;

  @Value("${server.address}")
  private String adrecaServidor;

  @LocalServerPort
  private int port;

  private String liniaEstatAmbHost(String host,
      String ruta) throws IOException {
    try (Socket socket = new Socket(InetAddress.getLoopbackAddress(), port);
        Writer sortida = new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.US_ASCII);
        BufferedReader entrada = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII))) {
      socket.setSoTimeout(10_000);
      sortida.write("GET " + ruta + " HTTP/1.1\r\nHost: " + host + "\r\nConnection: close\r\n\r\n");
      sortida.flush();
      return entrada.readLine();
    }
  }

  private static HttpEntity<Void> ambCapcaleraAjax() {
    HttpHeaders capcaleres = new HttpHeaders();
    capcaleres.set("X-Requested-With", "XMLHttpRequest");
    return new HttpEntity<>(capcaleres);
  }

  private ResponseEntity<Map<String, Object>> getJson(String url) {
    return restTemplate.exchange(url, HttpMethod.GET, null, new ParameterizedTypeReference<Map<String, Object>>() {
    });
  }

  @Test
  void sumario_bibliotecaBuida_retornaSumariAmbZeroLlibres() {
    ResponseEntity<Map<String, Object>> resposta = getJson("/librarian/sumario");

    assertThat(resposta.getStatusCode()).as("Codi de resposta del sumari")
        .isEqualTo(HttpStatus.OK);
    assertThat(resposta.getBody()).as("El sumari d'una biblioteca buida ha de tenir zero llibres")
        .containsEntry("libros", 0)
        .containsKey("fechaActualizacion");
  }

  @Test
  void libros_bibliotecaBuida_retornaPaginaBuida() {
    ResponseEntity<Map<String, Object>> resposta = getJson("/librarian/libros?numero_pagina=1&por_pagina=10&orden=POR_AUTOR&filtro_titulo=x");

    assertThat(resposta.getStatusCode()).as("Codi de resposta de llibres")
        .isEqualTo(HttpStatus.OK);
    assertThat(resposta.getBody()).as("La pàgina d'una biblioteca buida no ha de tenir resultats")
        .containsEntry("total", 0);
  }

  @Test
  void paginacio_senseNumeroPagina_usaPrimeraPagina() {
    for (String url : new String[] { "/librarian/libros", "/librarian/autores", "/librarian/generos", "/librarian/idiomas" }) {
      ResponseEntity<Map<String, Object>> resposta = getJson(url);

      assertThat(resposta.getStatusCode()).as("Sense numero_pagina, %s ha de retornar la primera pàgina", url)
          .isEqualTo(HttpStatus.OK);
      assertThat(resposta.getBody()).as("Pàgina buida per a %s", url)
          .containsEntry("total", 0);
    }
  }

  @Test
  void paginacio_valorsInvalids_retornaPeticioIncorrecta() {
    for (String url : new String[] { "/librarian/libros?numero_pagina=0", "/librarian/autores?por_pagina=-1", "/librarian/generos?numero_pagina=-2",
        "/librarian/idiomas?por_pagina=0", "/librarian/top_autores_propios?por_pagina=0" }) {
      ResponseEntity<String> resposta = restTemplate.getForEntity(url, String.class);

      assertThat(resposta.getStatusCode()).as("Paginació invàlida a %s", url)
          .isEqualTo(HttpStatus.BAD_REQUEST);
    }
  }

  @Test
  void peticio_hostExtern_esRebutjaPerDnsRebinding() throws IOException {
    for (String ruta : new String[] { "/librarian/sumario", "/librarian/", "/manage/health" }) {
      assertThat(liniaEstatAmbHost("atacant.example.com:" + port, ruta)).as("Una petició a %s amb host extern s'ha de rebutjar", ruta)
          .contains(" 403 ");
    }
  }

  @Test
  void peticio_hostLocal_esAccepta() throws IOException {
    for (String host : new String[] { "localhost:" + port, "127.0.0.1:" + port }) {
      assertThat(liniaEstatAmbHost(host, "/librarian/sumario")).as("Una petició amb host %s s'ha d'acceptar", host)
          .contains(" 200 ");
    }
  }

  @Test
  void servidor_configuracioPerDefecte_escoltaNomesEnLoopback() {
    assertThat(adrecaServidor).as("El servidor només ha d'escoltar a la interfície local")
        .isEqualTo("127.0.0.1");
  }

  @Test
  void peticioPost_senseCapcaleraAjax_esRebutja() {
    for (String url : new String[] { "/librarian/exit", "/librarian/updateData", "/librarian/updateCalibre",
        "/librarian/preferences/fecha_base?fechaBase=0", "/librarian/preferences/descarte?id=1&descartado=true" }) {
      ResponseEntity<String> resposta = restTemplate.postForEntity(url, null, String.class);

      assertThat(resposta.getStatusCode()).as("Un POST sense capçalera a %s s'ha de rebutjar", url)
          .isEqualTo(HttpStatus.FORBIDDEN);
    }
  }

  @Test
  void accionsQueModifiquenEstat_peticioGet_noEstanPermeses() {
    for (String url : new String[] { "/librarian/exit", "/librarian/updateData", "/librarian/updateCalibre" }) {
      ResponseEntity<String> resposta = restTemplate.getForEntity(url, String.class);

      assertThat(resposta.getStatusCode()).as("Un GET a %s no ha d'executar l'acció", url)
          .isEqualTo(HttpStatus.METHOD_NOT_ALLOWED);
    }
  }

  @Test
  void updateCalibre_postAmbCapcaleraAjax_retornaOk() {
    ResponseEntity<String> resposta = restTemplate.exchange("/librarian/updateCalibre", HttpMethod.POST, ambCapcaleraAjax(), String.class);

    assertThat(resposta.getStatusCode()).as("Un POST amb la capçalera s'ha d'acceptar")
        .isEqualTo(HttpStatus.OK);
  }

  @Test
  void actuator_perfilPerDefecte_exposaNomesHealthIInfo() {
    assertThat(restTemplate.getForEntity("/manage/health", String.class)
        .getStatusCode()).as("El endpoint health ha d'estar exposat")
        .isEqualTo(HttpStatus.OK);
    for (String url : new String[] { "/manage/env", "/manage/configprops", "/manage/loggers", "/manage/mappings" }) {
      assertThat(restTemplate.getForEntity(url, String.class)
          .getStatusCode()).as("%s no ha d'estar exposat", url)
          .isEqualTo(HttpStatus.NOT_FOUND);
    }
  }

  @Test
  void libros_ordreInexistent_retornaPeticioIncorrecta() {
    ResponseEntity<String> resposta = restTemplate.getForEntity("/librarian/libros?numero_pagina=1&orden=INEXISTENT", String.class);

    assertThat(resposta.getStatusCode()).as("Una ordenació inexistent ha de ser rebutjada")
        .isEqualTo(HttpStatus.BAD_REQUEST);
  }

  @Test
  void elements_bibliotecaBuida_retornenPaginesBuides() {
    for (String url : new String[] { "/librarian/autores?numero_pagina=1", "/librarian/generos?numero_pagina=1&orden=POR_LIBROS",
        "/librarian/idiomas?numero_pagina=1&desc=true", "/librarian/top_autores_propios", "/librarian/top_idiomas_propios",
        "/librarian/top_generos_propios" }) {
      ResponseEntity<Map<String, Object>> resposta = getJson(url);

      assertThat(resposta.getStatusCode()).as("Codi de resposta de %s", url)
          .isEqualTo(HttpStatus.OK);
      assertThat(resposta.getBody()).as("Pàgina buida per a %s", url)
          .containsEntry("total", 0);
    }
  }

  @Test
  void fechaBase_desarILlegir_retornaDataDesada() {
    long dataMillis = LocalDate.of(2023, 5, 17)
        .atStartOfDay(ZoneId.systemDefault())
        .toInstant()
        .toEpochMilli();

    ResponseEntity<String> desat = restTemplate.exchange("/librarian/preferences/fecha_base?fechaBase={data}", HttpMethod.POST, ambCapcaleraAjax(),
        String.class, dataMillis);
    ResponseEntity<Long> llegit = restTemplate.getForEntity("/librarian/preferences/fecha_base", Long.class);

    assertThat(desat.getStatusCode()).as("Codi de resposta en desar la data base")
        .isEqualTo(HttpStatus.OK);
    assertThat(llegit.getBody()).as("La data base llegida ha de coincidir amb la desada")
        .isEqualTo(dataMillis);
  }

  @Test
  void valoresPorDefecto_qualsevolEstat_retornaOk() {
    ResponseEntity<Map<String, Object>> resposta = getJson("/librarian/preferences/valores_por_defecto");

    assertThat(resposta.getStatusCode()).as("Codi de resposta dels valors per defecte")
        .isEqualTo(HttpStatus.OK);
    assertThat(resposta.getBody()).as("Els valors per defecte han d'incloure tots els marcats")
        .containsKeys("idiomasPreferidosMarcado", "autoresPreferidosMarcado", "generosPreferidosMarcado", "descartadosOcultosMarcado",
            "soloNoEnPropiedadMarcado");
  }

  @Test
  void paginaPrincipal_peticioGet_retornaHtml() {
    ResponseEntity<String> resposta = restTemplate.getForEntity("/librarian/", String.class);

    assertThat(resposta.getStatusCode()).as("Codi de resposta de la pàgina principal")
        .isEqualTo(HttpStatus.OK);
    assertThat(resposta.getBody()).as("La pàgina principal ha de ser HTML")
        .containsIgnoringCase("<html");
  }
}
