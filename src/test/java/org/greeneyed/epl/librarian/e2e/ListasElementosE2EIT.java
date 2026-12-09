package org.greeneyed.epl.librarian.e2e;

import static com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;

import org.assertj.core.api.Assertions;
import org.greeneyed.epl.librarian.e2e.paginas.ColumnaLibros;
import org.greeneyed.epl.librarian.e2e.paginas.PaginaPrincipal;
import org.greeneyed.epl.librarian.e2e.paginas.Seccion;
import org.greeneyed.epl.librarian.e2e.paginas.SeccionElementos;
import org.greeneyed.epl.librarian.e2e.paginas.SeccionLibrosCalibre;
import org.greeneyed.epl.librarian.services.PreferencesService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Request;
import com.microsoft.playwright.Route;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Tests e2e de las listas de autores, géneros e idiomas, que comparten
 * comportamiento: listado con el número de libros, ordenación, filtro,
 * favoritos y acceso a los libros de cada elemento.
 */
class ListasElementosE2EIT extends BaseE2E {

  /**
   * Datos esperados de cada lista con la biblioteca de prueba.
   */
  @Getter
  @RequiredArgsConstructor
  enum Lista {

    AUTORES(Seccion.AUTORES, "Solo autores favoritos", "/librarian/preferences/autoresFavoritos", DatosPruebaE2E.TOTAL_AUTORES,
        DatosPruebaE2E.AUTOR_COLECTIVO, "Frank Herbert", "2", DatosPruebaE2E.AUTOR_COLECTIVO, "rod", "Mercè Rodoreda", ColumnaLibros.AUTOR,
        new String[] { "Dune", "El mesías de Dune" }, PreferencesService::getAutoresPreferidos, EstadoAplicacionE2E::marcaAutoresFavoritos,
        "**/librarian/autores?**", "filtro_autor", SeccionLibrosCalibre::filtroAutor),

    GENEROS(Seccion.GENEROS, "Solo géneros favoritos", "/librarian/preferences/generosFavoritos", DatosPruebaE2E.TOTAL_GENEROS, "Ciencia ficción",
        "Ciencia ficción", "4", "Relatos", "infan", "Infantil", ColumnaLibros.GENEROS,
        new String[] { "Dune", "El mesías de Dune", "Fundación", "Yo, robot" }, PreferencesService::getGenerosPreferidos,
        EstadoAplicacionE2E::marcaGenerosFavoritos, null, null, null),

    IDIOMAS(Seccion.IDIOMAS, "Solo idiomas favoritos", "/librarian/preferences/idiomasFavoritos", DatosPruebaE2E.TOTAL_IDIOMAS, "Catalán", "Catalán",
        "2", "Español", "fran", "Francés", ColumnaLibros.IDIOMA, new String[] { "La plaça del Diamant" }, PreferencesService::getIdiomasPreferidos,
        EstadoAplicacionE2E::marcaIdiomasFavoritos, "**/librarian/idiomas?**", "filtro_idioma", SeccionLibrosCalibre::filtroIdioma);

    private final Seccion seccion;
    private final String interruptorFavoritos;
    private final String rutaFavoritos;
    private final int total;
    private final String primeroPorNombre;
    private final String elemento;
    private final String librosElemento;
    private final String conMasLibros;
    private final String textoFiltro;
    private final String resultadoFiltro;
    private final ColumnaLibros columnaBiblioteca;
    private final String[] novedadesElemento;
    private final Function<PreferencesService, Set<String>> favoritosGuardados;
    private final BiConsumer<EstadoAplicacionE2E, String[]> marcaFavoritos;
    /** Patrón de la petición de la lista, o nulo si no enlaza con Calibre. */
    private final String patronLista;
    private final String parametroFiltroCalibre;
    private final Function<SeccionLibrosCalibre, Locator> filtroCalibre;
  }

  private SeccionElementos abreLista(PaginaPrincipal principal,
      Lista lista) {
    principal.irA(lista.getSeccion());
    return principal.elementos();
  }

  @ParameterizedTest
  @EnumSource(Lista.class)
  void listado_cargaInicial_muestraElementosOrdenadosPorNombreConNumeroDeLibros(Lista lista) {
    SeccionElementos elementos = abreLista(abreAplicacion(), lista);

    assertThat(elementos.nombres()).hasCount(lista.getTotal());
    assertThat(elementos.nombres()
        .first()).hasText(lista.getPrimeroPorNombre());
    assertThat(elementos.librosDe(lista.getElemento())).hasText(lista.getLibrosElemento());
    assertThat(elementos.interruptorFavoritos(lista.getInterruptorFavoritos())).not()
        .isChecked();
  }

  @ParameterizedTest
  @EnumSource(Lista.class)
  void ordenacion_dosClicsEnNumeroDeLibros_muestraPrimeroElQueTieneMas(Lista lista) {
    SeccionElementos elementos = abreLista(abreAplicacion(), lista);
    assertThat(elementos.nombres()).hasCount(lista.getTotal());

    elementos.tabla()
        .ordenaPor(SeccionElementos.COLUMNA_LIBROS);
    elementos.tabla()
        .ordenaPor(SeccionElementos.COLUMNA_LIBROS);

    assertThat(elementos.nombres()
        .first()).hasText(lista.getConMasLibros());
  }

  @ParameterizedTest
  @EnumSource(Lista.class)
  void filtro_textoParcial_muestraSoloCoincidencias(Lista lista) {
    SeccionElementos elementos = abreLista(abreAplicacion(), lista);
    assertThat(elementos.nombres()).hasCount(lista.getTotal());

    elementos.filtra(lista.getTextoFiltro());

    assertThat(elementos.nombres()).hasText(new String[] { lista.getResultadoFiltro() });
  }

  @ParameterizedTest
  @EnumSource(Lista.class)
  void favorito_marcarCasilla_guardaPreferencia(Lista lista) {
    SeccionElementos elementos = abreLista(abreAplicacion(), lista);
    assertThat(elementos.nombres()).hasCount(lista.getTotal());

    pagina().waitForResponse(respuesta -> respuesta.url()
        .endsWith(lista.getRutaFavoritos()) && respuesta.ok(), () -> elementos.conmutaFavorito(lista.getElemento()));

    assertThat(elementos.casillaFavorito(lista.getElemento())).isChecked();
    Assertions.assertThat(lista.getFavoritosGuardados()
        .apply(preferencias()))
        .as("El elemento marcado se debe guardar como favorito")
        .containsExactly(lista.getElemento());
  }

  @ParameterizedTest
  @EnumSource(Lista.class)
  void favorito_desmarcarCasilla_loQuitaDeFavoritos(Lista lista) {
    lista.getMarcaFavoritos()
        .accept(estado(), new String[] { lista.getElemento() });
    SeccionElementos elementos = abreLista(abreAplicacion(), lista);
    assertThat(elementos.casillaFavorito(lista.getElemento())).isChecked();

    pagina().waitForResponse(respuesta -> respuesta.url()
        .endsWith(lista.getRutaFavoritos()) && respuesta.ok(), () -> elementos.conmutaFavorito(lista.getElemento()));

    assertThat(elementos.casillaFavorito(lista.getElemento())).not()
        .isChecked();
    Assertions.assertThat(lista.getFavoritosGuardados()
        .apply(preferencias()))
        .as("El elemento desmarcado ya no debe ser favorito")
        .isEmpty();
  }

  @ParameterizedTest
  @EnumSource(Lista.class)
  void favoritos_activarInterruptor_muestraSoloFavoritos(Lista lista) {
    lista.getMarcaFavoritos()
        .accept(estado(), new String[] { lista.getElemento() });
    SeccionElementos elementos = abreLista(abreAplicacion(), lista);
    assertThat(elementos.nombres()).hasCount(lista.getTotal());

    elementos.conmutaFavoritos(lista.getInterruptorFavoritos());

    assertThat(elementos.nombres()).hasText(new String[] { lista.getElemento() });
  }

  @ParameterizedTest
  @EnumSource(value = Lista.class, names = "GENEROS")
  void dobleClic_elemento_abreBibliotecaFiltradaPorEseElemento(Lista lista) {
    PaginaPrincipal principal = abreAplicacion();
    SeccionElementos elementos = abreLista(principal, lista);
    assertThat(elementos.nombres()).hasCount(lista.getTotal());

    elementos.abreLibrosConDobleClic(lista.getElemento());

    compruebaBibliotecaFiltrada(principal, lista);
  }

  @ParameterizedTest
  @EnumSource(value = Lista.class, names = { "AUTORES", "IDIOMAS" })
  void botonFiltroLibros_elemento_abreBibliotecaFiltradaPorEseElemento(Lista lista) {
    PaginaPrincipal principal = abreAplicacion();
    SeccionElementos elementos = abreLista(principal, lista);
    assertThat(elementos.nombres()).hasCount(lista.getTotal());

    elementos.abreLibrosEnBiblioteca(lista.getElemento());

    compruebaBibliotecaFiltrada(principal, lista);
  }

  @ParameterizedTest
  @EnumSource(value = Lista.class, names = { "AUTORES", "IDIOMAS" })
  void dobleClic_elementoConBotonFiltro_noCambiaDeSeccion(Lista lista) {
    PaginaPrincipal principal = abreAplicacion();
    SeccionElementos elementos = abreLista(principal, lista);
    assertThat(elementos.nombres()).hasCount(lista.getTotal());

    elementos.abreLibrosConDobleClic(lista.getElemento());

    assertThat(principal.opcionMenu(lista.getSeccion())).hasAttribute("aria-expanded", "true");
  }

  @ParameterizedTest
  @EnumSource(value = Lista.class, names = { "AUTORES", "IDIOMAS" })
  void botonFiltroCalibre_elementoConLibrosEnCalibre_abreCalibreFiltradaPorEseElemento(Lista lista) {
    modificaSumario(Map.of("integracionCalibreHabilitada", true));
    simulaLista(lista);
    List<Request> peticionesCalibre = registraPeticiones("**/librarian/calibre/libros?**");
    PaginaPrincipal principal = abreAplicacion();
    SeccionElementos elementos = abreLista(principal, lista);
    assertThat(elementos.botonFiltro(lista.getElemento(), SeccionElementos.COLUMNA_LIBROS)).hasCount(0);
    assertThat(elementos.librosEnCalibreDe(lista.getElemento())).hasText("3");

    elementos.abreLibrosEnCalibre(lista.getElemento());

    assertThat(principal.opcionMenu(Seccion.CALIBRE)).hasAttribute("aria-expanded", "true");
    assertThat(lista.getFiltroCalibre()
        .apply(principal.librosCalibre())).hasValue(lista.getElemento());
    String parametro = lista.getParametroFiltroCalibre() + "=" + URLEncoder.encode(lista.getElemento(), StandardCharsets.UTF_8);
    pagina().waitForCondition(() -> peticionesCalibre.stream()
        .anyMatch(peticion -> peticion.url()
            .contains(parametro)),
        new Page.WaitForConditionOptions().setTimeout(5_000));
  }

  private void simulaLista(Lista lista) {
    String cuerpo = "{\"total\":1,\"results\":[{\"nombre\":\"" + lista.getElemento() + "\",\"libros\":0,\"librosCalibre\":3,\"favorito\":false}]}";
    pagina().route(lista.getPatronLista(), ruta -> ruta.fulfill(new Route.FulfillOptions().setStatus(200)
        .setContentType("application/json")
        .setBody(cuerpo)));
  }

  private void compruebaBibliotecaFiltrada(PaginaPrincipal principal,
      Lista lista) {
    assertThat(principal.opcionMenu(Seccion.BIBLIOTECA)).hasAttribute("aria-expanded", "true");
    assertThat(principal.biblioteca()
        .filtro(lista.getColumnaBiblioteca())).hasValue(lista.getElemento());
    assertThat(principal.biblioteca()
        .titulos()).hasText(lista.getNovedadesElemento());
  }
}
