package org.greeneyed.epl.librarian.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;

import org.greeneyed.epl.librarian.e2e.paginas.PaginaPrincipal;
import org.greeneyed.epl.librarian.services.BibliotecaService;
import org.greeneyed.epl.librarian.services.PaisesAutoresRepositorio;
import org.greeneyed.epl.librarian.services.PreferencesService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.ActiveProfiles;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import com.microsoft.playwright.APIResponse;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Request;
import com.microsoft.playwright.Route;

/**
 * Base de los tests e2e: arranca la aplicación real en un puerto aleatorio con
 * la biblioteca de prueba y abre la interfaz en un navegador controlado por
 * Playwright.
 * <p>
 * Los tests interactúan con la interfaz a través de los objetos de página de
 * {@link org.greeneyed.epl.librarian.e2e.paginas}, de manera que una migración
 * del frontend solo debería obligar a adaptar esos objetos y no los tests.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = { "superportable=true" })
@ActiveProfiles("test")
public abstract class BaseE2E {

  private static final String BUNDLE_FRONTEND = "static/librarian/dist/main_build.js.gz";

  private static final ObjectMapper JSON = new ObjectMapper();

  @RegisterExtension
  static final NavegadorExtension NAVEGADOR = new NavegadorExtension();

  @LocalServerPort
  private int puerto;

  @Autowired
  private PreferencesService preferencesService;

  @Autowired
  private BibliotecaService bibliotecaService;

  @Autowired
  private PaisesAutoresRepositorio paisesAutoresRepositorio;

  private EstadoAplicacionE2E estado;

  @BeforeAll
  static void compruebaFrontendCompilado() {
    assertThat(new ClassPathResource(BUNDLE_FRONTEND).exists())
        .as("No se encuentra %s: hay que compilar el frontend antes de los tests e2e (mvn -Pe2e verify lo hace automáticamente)", BUNDLE_FRONTEND)
        .isTrue();
  }

  @BeforeEach
  void restableceEstado() {
    estado = new EstadoAplicacionE2E(preferencesService, bibliotecaService, paisesAutoresRepositorio);
    estado.restablece();
  }

  /**
   * Devuelve el estado de la aplicación, para preparar preferencias antes de
   * abrir la interfaz.
   *
   * @return estado de la aplicación del test en curso
   */
  protected EstadoAplicacionE2E estado() {
    return estado;
  }

  /**
   * Devuelve el servicio de preferencias, para comprobar qué ha guardado la
   * interfaz.
   *
   * @return servicio de preferencias de la aplicación arrancada
   */
  protected PreferencesService preferencias() {
    return preferencesService;
  }

  /**
   * Devuelve el repositorio de los países de los autores, para comprobar qué ha
   * guardado la interfaz.
   *
   * @return repositorio de la aplicación arrancada
   */
  protected PaisesAutoresRepositorio paisesAutores() {
    return paisesAutoresRepositorio;
  }

  /**
   * Devuelve la página del navegador del test en curso, para casos que los
   * objetos de página no cubren (p. ej. interceptar peticiones).
   *
   * @return página de Playwright
   */
  protected Page pagina() {
    return NAVEGADOR.getPagina();
  }

  /**
   * Devuelve la URL base del servidor arrancado para el test.
   *
   * @return URL con esquema, host y puerto, sin barra final
   */
  protected String urlBase() {
    return "http://localhost:" + puerto;
  }

  /**
   * Abre la página principal de la aplicación y espera a que la interfaz esté
   * cargada.
   *
   * @return objeto de página de la pantalla principal
   */
  protected PaginaPrincipal abreAplicacion() {
    return PaginaPrincipal.abre(pagina(), urlBase());
  }

  /**
   * Modifica la respuesta real del sumario con los valores indicados, para probar
   * opciones que dependen de la configuración (integración con Calibre, recarga
   * desde ePubLibre, miniaturas o versiones). Hay que llamarlo antes de abrir la
   * aplicación.
   *
   * @param cambios campos del sumario y valores que los sustituyen
   */
  protected void modificaSumario(Map<String, Object> cambios) {
    pagina().route("**/librarian/sumario", ruta -> {
      APIResponse respuesta = ruta.fetch();
      Map<String, Object> sumario = JSON.readValue(respuesta.body(), new TypeReference<Map<String, Object>>() {
      });
      sumario.putAll(cambios);
      ruta.fulfill(new Route.FulfillOptions().setResponse(respuesta)
          .setBody(JSON.writeValueAsString(sumario)));
    });
  }

  /**
   * Intercepta las peticiones a una ruta y responde con el estado indicado sin
   * llegar al servidor, para probar acciones con efectos no deseados en un test
   * (cerrar la aplicación, descargar de ePubLibre) o respuestas de error.
   *
   * @param patron patrón glob de la URL
   * @param estado código de estado HTTP de la respuesta
   * @return lista, que se llena a medida que llegan, de las peticiones
   *         interceptadas
   */
  protected List<Request> simulaRespuesta(String patron,
      int estado) {
    List<Request> peticiones = new CopyOnWriteArrayList<>();
    pagina().route(patron, ruta -> {
      peticiones.add(ruta.request());
      ruta.fulfill(new Route.FulfillOptions().setStatus(estado)
          .setBody("OK"));
    });
    return peticiones;
  }

  /**
   * Registra las peticiones a una ruta, que continúan hacia el servidor.
   *
   * @param patron patrón glob de la URL
   * @return lista, que se llena a medida que llegan, de las peticiones
   *         registradas
   */
  protected List<Request> registraPeticiones(String patron) {
    List<Request> peticiones = new CopyOnWriteArrayList<>();
    pagina().onRequest(peticion -> {
      if (peticion.url()
          .matches(globARegex(patron))) {
        peticiones.add(peticion);
      }
    });
    return peticiones;
  }

  /**
   * Comprueba que se ha enviado una única petición POST con la cabecera que exige
   * la protección CSRF del servidor.
   *
   * @param peticiones peticiones interceptadas o registradas
   */
  protected static void compruebaPostConCabeceraCsrf(List<Request> peticiones) {
    assertThat(peticiones).as("Se debe enviar una única petición POST con la cabecera de protección CSRF")
        .singleElement()
        .satisfies(peticion -> {
          assertThat(peticion.method()).as("Método HTTP")
              .isEqualTo("POST");
          assertThat(peticion.headerValue("x-requested-with")).as("Cabecera X-Requested-With")
              .isEqualTo("XMLHttpRequest");
        });
  }

  private static String globARegex(String patron) {
    return Pattern.quote(patron)
        .replace("**", "\\E.*\\Q");
  }
}
