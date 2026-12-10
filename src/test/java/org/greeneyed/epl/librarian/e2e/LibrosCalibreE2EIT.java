package org.greeneyed.epl.librarian.e2e;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;

import org.assertj.core.api.Assertions;
import org.greeneyed.epl.librarian.e2e.paginas.PaginaPrincipal;
import org.greeneyed.epl.librarian.e2e.paginas.Seccion;
import org.greeneyed.epl.librarian.e2e.paginas.SeccionLibrosCalibre;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Request;
import com.microsoft.playwright.options.BoundingBox;
import com.microsoft.playwright.Route;

/**
 * Tests e2e de la sección de libros de Calibre. El servidor de prueba no tiene
 * Calibre, de manera que el sumario se modifica para habilitar la integración y
 * la lista de libros se simula.
 */
class LibrosCalibreE2EIT extends BaseE2E {

  private static final String PATRON_LIBROS_CALIBRE = "**/librarian/calibre/libros?**";

  private static final String LIBROS_CALIBRE = """
      {"total":2,"results":[
        {"idCalibre":1,"titulo":"Good Omens","autor":"Terry Pratchett & Neil Gaiman","idioma":"Inglés","coleccion":"Discworld","volumen":1,"coleccionCompleta":"Discworld [1]","idsEpl":[3],"enBiblioteca":true,"generos":"Humor,Fantasía",
         "uuid":"0f8b7c2e-3d4a-4b5c-9d6e-7f8091a2b3c4","puntuacionCalibre":3.5,"notasCalibre":"Notas escritas en Calibre"},
        {"idCalibre":2,"titulo":"Libro propio","autor":"Autora Desconocida","idioma":"Español","idsEpl":[],"enBiblioteca":false,
         "uuid":"22222222-2222-2222-2222-222222222222","datosPropios":{"puntuacion":2}}
      ]}
      """;

  private List<String> simulaLibrosCalibre() {
    List<String> urls = new CopyOnWriteArrayList<>();
    pagina().route(PATRON_LIBROS_CALIBRE, ruta -> {
      urls.add(ruta.request()
          .url());
      ruta.fulfill(new Route.FulfillOptions().setStatus(200)
          .setContentType("application/json")
          .setBody(LIBROS_CALIBRE));
    });
    return urls;
  }

  @Test
  void menu_sinIntegracionCalibre_noMuestraOpcionCalibre() {
    PaginaPrincipal principal = abreAplicacion();

    assertThat(principal.opcionMenu(Seccion.BIBLIOTECA)).isVisible();
    assertThat(principal.opcionMenu(Seccion.CALIBRE)).hasCount(0);
  }

  @Test
  void menu_conIntegracionCalibre_muestraLibrosDeCalibre() {
    modificaSumario(Map.of("integracionCalibreHabilitada", true));
    simulaLibrosCalibre();
    PaginaPrincipal principal = abreAplicacion();

    principal.irA(Seccion.CALIBRE);

    SeccionLibrosCalibre calibre = principal.librosCalibre();
    assertThat(principal.opcionMenu(Seccion.CALIBRE)).hasClass(Pattern.compile("\\bactive\\b"));
    assertThat(calibre.titulos()).hasText(new String[] { "Good Omens", "Libro propio" });
    assertThat(calibre.tabla()
        .celdasColumna("Coleccion")).hasText(new String[] { "Discworld [1]", "" });
    assertThat(calibre.iconoBiblioteca("Good Omens")).hasClass(Pattern.compile("\\bfa-check\\b"));
    assertThat(calibre.iconoBiblioteca("Libro propio")).hasClass(Pattern.compile("\\bfa-times\\b"));
  }

  @Test
  void paginacion_conLibros_muestraSelectorPorPaginaEnLaMismaFilaQueLaPaginacion() {
    modificaSumario(Map.of("integracionCalibreHabilitada", true));
    simulaLibrosCalibre();
    PaginaPrincipal principal = abreAplicacion();
    principal.irA(Seccion.CALIBRE);
    SeccionLibrosCalibre calibre = principal.librosCalibre();
    assertThat(calibre.titulos()).hasCount(2);

    BoundingBox selector = calibre.selectorPorPagina()
        .boundingBox();
    BoundingBox paginacion = calibre.paginacionSuperior()
        .boundingBox();

    assertThat(selector.y).as("El selector por página debe estar en la fila de la paginación, como en la biblioteca")
        .isBetween(paginacion.y - selector.height, paginacion.y + paginacion.height);
    assertThat(selector.x).as("El selector por página debe quedar a la derecha de la paginación")
        .isGreaterThanOrEqualTo(paginacion.x);
  }

  @Test
  void filtro_clicBotonColeccion_escribeColeccionEnFiltroYLaPide() {
    modificaSumario(Map.of("integracionCalibreHabilitada", true));
    List<String> urls = simulaLibrosCalibre();
    PaginaPrincipal principal = abreAplicacion();
    principal.irA(Seccion.CALIBRE);
    SeccionLibrosCalibre calibre = principal.librosCalibre();
    assertThat(calibre.titulos()).hasCount(2);
    assertThat(calibre.botonFiltroColeccion("Libro propio")).hasCount(0);

    calibre.filtraPorColeccionDe("Good Omens");

    assertThat(calibre.filtroColeccion()).hasValue("Discworld");
    pagina().waitForCondition(() -> urls.stream()
        .anyMatch(url -> url.contains("filtro_coleccion=Discworld") && url.contains("numero_pagina=1")),
        new Page.WaitForConditionOptions().setTimeout(5_000));
  }

  @Test
  void filtro_clicBotonAutor_escribeAutorEnFiltroYLoPide() {
    modificaSumario(Map.of("integracionCalibreHabilitada", true));
    List<String> urls = simulaLibrosCalibre();
    PaginaPrincipal principal = abreAplicacion();
    principal.irA(Seccion.CALIBRE);
    SeccionLibrosCalibre calibre = principal.librosCalibre();
    assertThat(calibre.botonesFiltroAutor("Good Omens")).hasCount(2);

    calibre.filtraPorAutor("Good Omens", "Neil Gaiman");

    assertThat(calibre.filtroAutor()).hasValue("Neil Gaiman");
    pagina().waitForCondition(() -> urls.stream()
        .anyMatch(url -> url.contains("filtro_autor=Neil+Gaiman") && url.contains("numero_pagina=1")),
        new Page.WaitForConditionOptions().setTimeout(5_000));
  }

  @Test
  void filtro_clicBotonIdioma_escribeIdiomaEnFiltroYLoPide() {
    modificaSumario(Map.of("integracionCalibreHabilitada", true));
    List<String> urls = simulaLibrosCalibre();
    PaginaPrincipal principal = abreAplicacion();
    principal.irA(Seccion.CALIBRE);
    SeccionLibrosCalibre calibre = principal.librosCalibre();
    assertThat(calibre.titulos()).hasCount(2);

    calibre.filtraPorIdiomaDe("Libro propio");

    assertThat(calibre.filtroIdioma()).hasValue("Español");
    pagina().waitForCondition(() -> urls.stream()
        .anyMatch(url -> url.contains("filtro_idioma=Espa%C3%B1ol") && url.contains("numero_pagina=1")),
        new Page.WaitForConditionOptions().setTimeout(5_000));
  }

  @Test
  void filtro_clicBotonGenero_escribeGeneroEnFiltroYLoPide() {
    modificaSumario(Map.of("integracionCalibreHabilitada", true));
    List<String> urls = simulaLibrosCalibre();
    SeccionLibrosCalibre calibre = abreCalibre();
    assertThat(calibre.botonesFiltroGenero("Good Omens")).hasCount(2);
    assertThat(calibre.botonesFiltroGenero("Libro propio")).hasCount(0);

    calibre.filtraPorGenero("Good Omens", "Fantasía");

    assertThat(calibre.filtroGenero()).hasValue("Fantasía");
    esperaUrl(urls, "filtro_genero=Fantas%C3%ADa");
  }

  @Test
  void filtro_borrarConIcono_vaciaFiltroYPideLosLibrosSinFiltrar() {
    modificaSumario(Map.of("integracionCalibreHabilitada", true));
    List<String> urls = simulaLibrosCalibre();
    SeccionLibrosCalibre calibre = abreCalibre();
    calibre.filtraPorIdiomaDe("Libro propio");
    assertThat(calibre.filtroIdioma()).hasValue("Español");
    esperaUrl(urls, "filtro_idioma=Espa%C3%B1ol");
    int peticionesPrevias = urls.size();

    calibre.borraFiltro(calibre.filtroIdioma());

    assertThat(calibre.filtroIdioma()).hasValue("");
    pagina().waitForCondition(() -> urls.stream()
        .skip(peticionesPrevias)
        .anyMatch(url -> url.contains("filtro_idioma=&")), new Page.WaitForConditionOptions().setTimeout(5_000));
  }

  private SeccionLibrosCalibre abreCalibre() {
    PaginaPrincipal principal = abreAplicacion();
    principal.irA(Seccion.CALIBRE);
    SeccionLibrosCalibre calibre = principal.librosCalibre();
    assertThat(calibre.titulos()).hasCount(2);
    return calibre;
  }

  private void esperaUrl(List<String> urls,
      String parametro) {
    pagina().waitForCondition(() -> urls.stream()
        .anyMatch(url -> url.contains(parametro)), new Page.WaitForConditionOptions().setTimeout(5_000));
  }

  @ParameterizedTest
  @CsvSource({ "Autor, favoritos_autores", "Idioma, favoritos_idiomas" })
  void interruptorFavoritos_activar_pideSoloFavoritos(String columna,
      String parametro) {
    modificaSumario(Map.of("integracionCalibreHabilitada", true));
    List<String> urls = simulaLibrosCalibre();
    SeccionLibrosCalibre calibre = abreCalibre();
    assertThat(calibre.interruptorFavoritos(columna)).not()
        .isChecked();

    calibre.conmutaFavoritos(columna);

    assertThat(calibre.interruptorFavoritos(columna)).isChecked();
    esperaUrl(urls, parametro + "=true");
  }

  @Test
  void filtro_clicBotonAutorConFavoritosActivos_desactivaFavoritosDeAutores() {
    modificaSumario(Map.of("integracionCalibreHabilitada", true));
    List<String> urls = simulaLibrosCalibre();
    SeccionLibrosCalibre calibre = abreCalibre();
    calibre.conmutaFavoritos(SeccionLibrosCalibre.COLUMNA_AUTOR);
    calibre.conmutaFavoritos(SeccionLibrosCalibre.COLUMNA_IDIOMA);
    esperaUrl(urls, "favoritos_idiomas=true");

    calibre.filtraPorAutor("Good Omens", "Neil Gaiman");

    assertThat(calibre.interruptorFavoritos(SeccionLibrosCalibre.COLUMNA_AUTOR)).not()
        .isChecked();
    assertThat(calibre.interruptorFavoritos(SeccionLibrosCalibre.COLUMNA_IDIOMA)).isChecked();
    esperaUrl(urls, "filtro_autor=Neil+Gaiman");
    Assertions.assertThat(urls.get(urls.size() - 1))
        .as("La petición filtrada no debe pedir solo autores favoritos")
        .contains("favoritos_autores=false", "favoritos_idiomas=true");
  }

  private List<Request> simulaGuardadoDatos() {
    List<Request> peticiones = new CopyOnWriteArrayList<>();
    pagina().route("**/librarian/calibre/libros/*/datos", ruta -> {
      peticiones.add(ruta.request());
      ruta.fulfill(new Route.FulfillOptions().setStatus(200)
          .setContentType("application/json")
          .setBody(ruta.request()
              .postData()));
    });
    return peticiones;
  }

  private void esperaPeticiones(List<Request> peticiones) {
    pagina().waitForCondition(() -> !peticiones.isEmpty(), new Page.WaitForConditionOptions().setTimeout(5_000));
  }

  @Test
  void puntuacion_clicEstrella_guardaPuntuacionConservandoNotas() {
    modificaSumario(Map.of("integracionCalibreHabilitada", true));
    simulaLibrosCalibre();
    List<Request> guardados = simulaGuardadoDatos();
    SeccionLibrosCalibre calibre = abreCalibre();

    calibre.puntua("Good Omens", 4);

    esperaPeticiones(guardados);
    Request peticion = guardados.get(0);
    Assertions.assertThat(peticion.method())
        .as("Los datos se guardan con PUT")
        .isEqualTo("PUT");
    Assertions.assertThat(peticion.url())
        .as("La URL lleva el uuid del libro")
        .endsWith("/librarian/calibre/libros/0f8b7c2e-3d4a-4b5c-9d6e-7f8091a2b3c4/datos");
    Assertions.assertThat(peticion.headerValue("x-requested-with"))
        .as("Cabecera de protección CSRF")
        .isEqualTo("XMLHttpRequest");
    Assertions.assertThat(peticion.postData())
        .as("Se envía la puntuación elegida")
        .contains("\"puntuacion\":4");
    assertThat(principalNotificaciones()).containsText("Puntuación guardada.");
  }

  @Test
  void notas_detalle_muestraDatosDeCalibreYGuardaNotasConservandoPuntuacion() {
    modificaSumario(Map.of("integracionCalibreHabilitada", true));
    simulaLibrosCalibre();
    List<Request> guardados = simulaGuardadoDatos();
    SeccionLibrosCalibre calibre = abreCalibre();

    calibre.abreDetalle("Good Omens");
    assertThat(calibre.detalle()).containsText("Puntuación en Calibre: 3.5");
    assertThat(calibre.detalle()).containsText("Notas escritas en Calibre");
    calibre.abreDetalle("Good Omens");
    calibre.abreDetalle("Libro propio");
    calibre.guardaNotas("Pendiente de releer");

    esperaPeticiones(guardados);
    Assertions.assertThat(guardados.get(0)
        .postData())
        .as("Se envían las notas y la puntuación que ya tenía")
        .contains("\"notas\":\"Pendiente de releer\"", "\"puntuacion\":2");
    assertThat(principalNotificaciones()).containsText("Notas guardadas.");
  }

  @Test
  void ordenacion_clicCabeceraPuntuacion_pideOrdenarPorPuntuacion() {
    modificaSumario(Map.of("integracionCalibreHabilitada", true));
    List<String> urls = simulaLibrosCalibre();
    SeccionLibrosCalibre calibre = abreCalibre();

    calibre.tabla()
        .ordenaPor("Puntuación");

    esperaUrl(urls, "orden=POR_PUNTUACION");
  }

  @Test
  void filtro_marcarSoloPuntuados_pideSoloLosPuntuadosDesdeLaPrimeraPagina() {
    modificaSumario(Map.of("integracionCalibreHabilitada", true));
    List<String> urls = simulaLibrosCalibre();
    SeccionLibrosCalibre calibre = abreCalibre();

    calibre.conmutaSoloPuntuados();

    assertThat(calibre.casillaSoloPuntuados()).isChecked();
    esperaUrl(urls, "solo_puntuados=true");
    Assertions.assertThat(urls.get(urls.size() - 1))
        .as("Al filtrar se vuelve a la primera página")
        .contains("numero_pagina=1");
  }

  private Locator principalNotificaciones() {
    return pagina().locator(".notices .notification");
  }

  @Test
  void interruptor_soloNoEnBiblioteca_pideSoloLibrosFueraDeLaBiblioteca() {
    modificaSumario(Map.of("integracionCalibreHabilitada", true));
    List<String> urls = simulaLibrosCalibre();
    PaginaPrincipal principal = abreAplicacion();
    principal.irA(Seccion.CALIBRE);
    SeccionLibrosCalibre calibre = principal.librosCalibre();
    assertThat(calibre.titulos()).hasCount(2);

    calibre.conmutaSoloNoEnBiblioteca();

    pagina().waitForCondition(() -> urls.stream()
        .anyMatch(url -> url.contains("solo_no_en_biblioteca=true")), new Page.WaitForConditionOptions().setTimeout(5_000));
  }
}
