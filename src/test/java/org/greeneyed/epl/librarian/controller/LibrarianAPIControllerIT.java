package org.greeneyed.epl.librarian.controller;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.core.ParameterizedTypeReference;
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

    ResponseEntity<String> desat = restTemplate.postForEntity("/librarian/preferences/fecha_base?fechaBase={data}", null, String.class, dataMillis);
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
