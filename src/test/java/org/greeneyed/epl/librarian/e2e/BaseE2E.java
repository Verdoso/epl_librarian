package org.greeneyed.epl.librarian.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;

import org.greeneyed.epl.librarian.e2e.pagines.PaginaPrincipal;
import org.greeneyed.epl.librarian.services.BibliotecaService;
import org.greeneyed.epl.librarian.services.PreferencesService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.ActiveProfiles;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Request;
import com.microsoft.playwright.Route;

/**
 * Base dels tests e2e: arrenca l'aplicació real en un port aleatori amb la
 * biblioteca de prova i obre la interfície en un navegador controlat per
 * Playwright.
 * <p>
 * Els tests interactuen amb la interfície a través dels objectes de pàgina de
 * {@link org.greeneyed.epl.librarian.e2e.pagines}, de manera que una migració
 * del frontend només hauria d'obligar a adaptar aquests objectes i no els
 * tests.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = { "superportable=true" })
@ActiveProfiles("test")
public abstract class BaseE2E {

  private static final String BUNDLE_FRONTEND = "static/librarian/dist/main_build.js.gz";

  private static final ObjectMapper JSON = new ObjectMapper();

  @RegisterExtension
  static final NavegadorExtension NAVEGADOR = new NavegadorExtension();

  @LocalServerPort
  private int port;

  @Autowired
  private PreferencesService preferencesService;

  @Autowired
  private BibliotecaService bibliotecaService;

  private EstatAplicacioE2E estat;

  @BeforeAll
  static void comprovaFrontendCompilat() {
    assertThat(new ClassPathResource(BUNDLE_FRONTEND).exists())
        .as("No es troba %s: cal compilar el frontend abans dels tests e2e (mvn -Pe2e verify ho fa automàticament)", BUNDLE_FRONTEND)
        .isTrue();
  }

  @BeforeEach
  void restableixEstat() {
    estat = new EstatAplicacioE2E(preferencesService, bibliotecaService);
    estat.restableix();
  }

  /**
   * Retorna l'estat de l'aplicació, per preparar preferències abans d'obrir la
   * interfície.
   *
   * @return estat de l'aplicació del test en curs
   */
  protected EstatAplicacioE2E estat() {
    return estat;
  }

  /**
   * Retorna el servei de preferències, per comprovar què ha desat la interfície.
   *
   * @return servei de preferències de l'aplicació arrencada
   */
  protected PreferencesService preferencies() {
    return preferencesService;
  }

  /**
   * Retorna la pàgina del navegador del test en curs, per a casos que els
   * objectes de pàgina no cobreixen (p. ex. interceptar peticions).
   *
   * @return pàgina de Playwright
   */
  protected Page pagina() {
    return NAVEGADOR.getPagina();
  }

  /**
   * Retorna l'URL base del servidor arrencat per al test.
   *
   * @return URL amb esquema, host i port, sense barra final
   */
  protected String urlBase() {
    return "http://localhost:" + port;
  }

  /**
   * Obre la pàgina principal de l'aplicació i espera que la interfície estigui
   * carregada.
   *
   * @return objecte de pàgina de la pantalla principal
   */
  protected PaginaPrincipal obreAplicacio() {
    return PaginaPrincipal.obre(pagina(), urlBase());
  }

  /**
   * Modifica la resposta real del sumari amb els valors indicats, per provar
   * opcions que depenen de la configuració (integració amb Calibre, recàrrega des
   * d'ePubLibre, miniatures o versions). Cal cridar-lo abans d'obrir l'aplicació.
   *
   * @param canvis camps del sumari i valors que els substitueixen
   */
  protected void modificaSumari(Map<String, Object> canvis) {
    pagina().route("**/librarian/sumario", ruta -> {
      APIResponse resposta = ruta.fetch();
      try {
        Map<String, Object> sumari = JSON.readValue(resposta.body(), new TypeReference<Map<String, Object>>() {
        });
        sumari.putAll(canvis);
        ruta.fulfill(new Route.FulfillOptions().setResponse(resposta)
            .setBody(JSON.writeValueAsString(sumari)));
      } catch (IOException e) {
        throw new UncheckedIOException("No s'ha pogut modificar el sumari", e);
      }
    });
  }

  /**
   * Intercepta les peticions a una ruta i hi respon amb l'estat indicat sense
   * arribar al servidor, per provar accions amb efectes no desitjats en un test
   * (tancar l'aplicació, descarregar d'ePubLibre) o respostes d'error.
   *
   * @param patro patró glob de l'URL
   * @param estat codi d'estat HTTP de la resposta
   * @return llista, que s'omple a mesura que arriben, de les peticions
   *         interceptades
   */
  protected List<Request> simulaResposta(String patro,
      int estat) {
    List<Request> peticions = new CopyOnWriteArrayList<>();
    pagina().route(patro, ruta -> {
      peticions.add(ruta.request());
      ruta.fulfill(new Route.FulfillOptions().setStatus(estat)
          .setBody("OK"));
    });
    return peticions;
  }

  /**
   * Registra les peticions a una ruta, que continuen cap al servidor.
   *
   * @param patro patró glob de l'URL
   * @return llista, que s'omple a mesura que arriben, de les peticions
   *         registrades
   */
  protected List<Request> registraPeticions(String patro) {
    List<Request> peticions = new CopyOnWriteArrayList<>();
    pagina().onRequest(peticio -> {
      if (peticio.url()
          .matches(globARegex(patro))) {
        peticions.add(peticio);
      }
    });
    return peticions;
  }

  /**
   * Comprova que s'ha enviat una única petició POST amb la capçalera que exigeix
   * la protecció CSRF del servidor.
   *
   * @param peticions peticions interceptades o registrades
   */
  protected static void comprovaPostAmbCapcaleraCsrf(List<Request> peticions) {
    assertThat(peticions).as("S'ha d'enviar una única petició POST amb la capçalera de protecció CSRF")
        .singleElement()
        .satisfies(peticio -> {
          assertThat(peticio.method()).as("Mètode HTTP")
              .isEqualTo("POST");
          assertThat(peticio.headerValue("x-requested-with")).as("Capçalera X-Requested-With")
              .isEqualTo("XMLHttpRequest");
        });
  }

  private static String globARegex(String patro) {
    return Pattern.quote(patro)
        .replace("**", "\\E.*\\Q");
  }
}
